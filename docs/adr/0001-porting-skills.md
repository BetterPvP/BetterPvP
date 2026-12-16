# Porting a skill onto interactions

How to move a Champions skill off listeners and onto core's interaction system, as the Assassin pilot did (CLANS-227).
[ADR 0001](0001-champions-skills-on-interactions.md) says why. This page says how, for CLANS-228 and later roles.

Every loaded skill now runs on interactions, and the listener path is gone (CLANS-228): `SkillListener` only runs the
gates and calls back into the interaction, `SkillActivationListener` no longer turns clicks and drops into uses, and the
listener base types (`InteractSkill`, `ToggleSkill`, `ChannelSkill`, `ChargeSkill`, `BowChargeSkill`, `PrepareSkill`,
`PrepareArrowSkill`, `ActiveToggleSkill`, `CooldownToggleSkill`) and core's `PlayerUseToggleSkillEvent` were deleted.
Where this page names them, it says what a skill used to be. A new skill is written the ported way from the start.

## The shape

A ported skill is two classes and one binding.

- **The skill class** keeps its config, level scaling, description, tags and anything the UI reads. It stops
  implementing `InteractSkill` and `Listener`, and loses `canUse`, `activate`, `getActions` and its `@EventHandler`
  methods. Getters the interaction needs become package-private (or `@Getter`).
- **An interaction class** next to it, `<Skill>Interaction extends SkillInteraction<Skill>`. It has an `@Inject`
  constructor taking the skill, `SkillLevelService`, `SkillCosts` and whatever the behaviour uses, and passes its
  trigger to `super`. It is a `@Singleton` and holds no per-player state.
- **One line in the role's module** (`AssassinInteractions` for Assassin):
  `@Binds @IntoSet SkillInteraction<?> leap(LeapInteraction interaction);`. Include the module from
  `ChampionsModule`. A skill runs on interactions exactly when it is bound, so nothing else has to change.

`AssassinInteractionsTest` shows the test each role module wants: every ported skill bound once, and no ported skill
left a `Listener`, an `InteractSkill` or an `@EventHandler`.

## Where each piece of the old skill goes

| Before | After |
|---|---|
| `activate(player, level)` | `start(player, level, context)`. Return `Success.ADVANCE`, or `Running` to keep going. |
| Work in `canUse` that happens even when the skill can't be paid for (Leap's wall kick, Blink's deblink) | `beforeCosts`. Return a result to end the use there with no cost and no cooldown (the use event is cancelled, so stats don't count it). Return null to go on. |
| A refusal in `canUse` ("no charges left") | `beforeCosts` returning `Fail(CONDITIONS)` after messaging the player. |
| A plain gate that sends no message | `addStartCondition` in the constructor. |
| Energy and cooldown | Nothing: `SkillCosts` charges them, through the stat lookup, inside the use event. A delayed skill's cooldown starts when the execution ends. |
| Channel ticks (`isHolding`, an updater over a map of players) | `tick(player, level, context)` on later runs of a `Running` result. |
| `ChannelSkill`'s silence, stun, levitation and water listeners | `ChannelInterrupts.of(skill)` added as sustain conditions. |
| Charge kept in a `WeakHashMap<Player, ChargeData>` | `context.set(SkillInteraction.CHARGE, data)`. `RunningSkills` reads it for the action bar. |
| The channel shield | Override `blockingItem`. `SkillActivationListener` asks `RunningSkills`. |
| Clean-up when the channel stops | `end(player, level, context, result)`, which runs however the execution ended. |
| Per-player maps that outlive one use (Blink's origin, Flash's charges) | `ActorStateStore` with an `ActorKey`. State is dropped on quit and death; use `ActorKey.keptOnDeath` for state that survived death before. |
| A passive's `DamageEvent` handler | A passive `SkillInteraction` on `EarlyDamageInputs.DAMAGE_DEALT_<PRIORITY>` (or `DAMAGE_TAKEN_…`) matching the handler's old priority. Read the event from `InputMeta.DAMAGE_EVENT`. |
| An active skill's own damage, tick or other background handler | An inner `SkillInteraction` returned from `getBackground()`, on an input that allows several roots (`TICK`, the damage inputs). It runs whatever the player holds, as the listener did. |
| `UpdateEvent` loops over every player with the skill | A background interaction on `TICK`. Use `Bukkit.getCurrentTick() % n` for a slower period. |

## Projectile skills

A skill that fires projectiles extends `ProjectileSkillInteraction<Skill, P>` instead of `SkillInteraction` (CLANS-218).
It doesn't write `start`: it writes `launch(player, level, direction, modifiers)`, which fires **one** projectile in
`direction`, and optionally `fired(...)` for what happens once per use (sounds, state). `ProjectileVolley` calls
`launch` once per direction of the use's `ProjectileModifiers`: a count (the skill's `PROJECTILE_COUNT` stat, from a
base of `baseCount`), a spread in degrees, and what each projectile carries (damage multiplier, pierces, chains). Without
augments that is one projectile straight ahead, so a ported skill behaves as before. Apply `modifiers.damage(...)` to
each projectile's damage, and honour `pierces` and `chains` where the projectile stops on a hit; the projectile
augments (CLANS-220) set them by overriding `modifiers`.

A projectile that lives on after the launch (a `Projectile` subclass with its own tick) implements `SkillProjectile`
and is handed to `SkillProjectiles.track`. That ticks it, finishes it when it is done or its caster loses the skill,
and discards it when they quit or die, instead of a map in the skill and an `@UpdateEvent` loop. `SkillProjectiles.of`
finds a caster's projectiles again (Phantom Blade recalls to its blade this way). Call `SkillProjectiles.discard` from
the skill's `invalidatePlayer` if unequipping removed them before.

`PhantomBladeInteraction` is the example.

### Prepared arrows

A bow skill that is readied on a click and carried by the next arrow (a `PrepareArrowSkill`) extends
`PreparedArrowSkillInteraction<Skill>` (CLANS-218). The skill class extends `Skill` and implements
`PreparedArrowSkill` instead of `PrepareArrowSkill`, which keeps the "arrow" lore tag, the "prepared" message, the
cancellable cooldown and the cost rules (the click checks the cooldown, the shot starts it). The interaction writes
`hit(caster, target, level)` (the old `onHit`) and `trail(location)` (the old `displayTrail`), and optionally
`prepared` (the click's sound), `armed` (once per arrow, the old `processEntityShootBowEvent`) and `fired` (once per
shot, the old `onFire`).

The click is the use: it fires the use event, and its `fire` *readies* the next shot instead of launching, remembering
how the use's `ProjectileModifiers` are changed. `PreparedArrows` keeps that per player, through death, until the shot,
a quit or the skill leaving the build. The shot is a background interaction on `BOW_SHOOT`: it starts the cooldown and
fires the volley with the bow's own arrow first, so without augments the shot is the bow's arrow as before. The hit is
a background interaction on `DAMAGE_DEALT_NORMAL`, where the listener's handler ran. Because the background is the
skill's own even under an override, Multishot, Pierce and Chain work on every prepared arrow without knowing it:

- **Multishot** spawns the extra arrows beside the bow's, at its speed, draw strength and critical state, not
  pickable. The arrows of a shot share their hits, so a target another arrow already hit takes no damage and no effect.
- **Pierce** raises the arrow's pierce level, and the arrow carries the skill to `1 + pierces` targets, each pass at
  the pierce damage. `ArrowListener` leaves a piercing arrow in flight after a hit.
- **Chain** jumps on from each hit, dealing the jump's damage and the skill's effect.

Echo doesn't claim a prepared arrow: its use only readies the next shot, so a recast would ready it again.

A Ranger arrow that reacts to landing on a block adds a background interaction on `PROJECTILE_HIT` to its
`getBackground()` and finds its arrow with `PreparedArrows.find`. `SilencingArrowInteraction` is the example.

## What the adapter keeps the same

- **The use event.** An active skill fires a `SkillInteractionUseEvent`, which is a `PlayerUseInteractSkillEvent`, so
  every gate (disabled, slowed, silenced, stunned, safe zones, game rules) and every watcher (stats, quests, portable
  classes) behaves as before, in the same order. `SkillListener` calls back into the interaction for the costs at
  HIGH and `start` at HIGHEST. Passives and background interactions never fire it (they never did).
- **Clicks.** A click skill gets a second root for the sneaking variant of its click, and refuses clicks on blocks
  `SkillActivationListener` skipped (`BlockKinds.usable`) and the click right after opening a door.
- **Listener priority.** `EarlyDamageInputs` fire at LOW, NORMAL, HIGH and HIGHEST, to actor chains only, so a passive
  keeps its place among the other damage listeners. Core's `DAMAGE_DEALT` and `DAMAGE_TAKEN` still fire at MONITOR.
- **Level.** Fixed from `SkillLevelService` when the execution starts and passed to every hook.

## Differences to know about

These are deliberate, and each was checked against the listener version.

- Core cancels the `PlayerInteractEvent` when a skill starts. The listener version left it uncancelled.
- The held item's own interaction chain wins a click that a skill also binds (CLANS-226).
- Early damage inputs skip a hit that is already cancelled. Blink's old suffocation handler didn't, which only
  mattered for a hit another plugin cancelled before NORMAL.
- Blink's origin is dropped on death, so a respawned player can't deblink to where they died.
- Flash doesn't recharge while the player is dead (actor chains aren't ticked for a dead player), so a charge can come
  up to one recharge period later after a respawn. Flash's charges are kept through death, as before.

## Channels, toggles and what stays a listener (Knight, CLANS-228)

- **A channel** is one `Running` execution: return `new InteractionResult.Running(Long.MAX_VALUE)` and stop it from
  `tick` by returning a success. Per-use state (Riposte's raise time, Vanguard's Might's phase) goes in the context, so
  each use starts clean. A background interaction reads the running execution through `RunningSkills.context` or
  `find` (Defensive Stance's block, Riposte's parry, Vanguard's Might's absorb). Add `ChannelInterrupts.of(skill)` as
  sustain conditions, or call `ChannelInterrupts.interrupted` from `tick` when the skill reacts to an interrupt rather
  than ending on one (Vanguard's Might).
- **A toggle** starts on `DROP_ITEM` with `ToggleDrops.weaponDropped()` as a start condition, and returns true from
  `firesUseEvent()` (it is passive but used like an active skill).
- **The ported class drops `ChannelSkill` or `CooldownToggleSkill`**, since both bring listener behaviour. It
  implements `ChannelledSkill` or `ToggledSkill` instead, which lore, the "used" message, weapon boosts and Echo
  eligibility read, so nothing a player sees changes.
- **A shield** while running is `blockingItem`; a shield while idle (Shield Smash, Unstoppable Force when ready) is
  `idleBlockingItem`.
- **A skill that isn't a `CooldownSkill`** but has a cooldown of its own (Unstoppable Force) checks it in
  `beforeCosts` and starts it in `end`.
- **What may stay a listener.** An interaction implements `Listener` only for events core has no input for: velocity
  (Bull's Charge), effects received (Unstoppable Force), allies who don't have the skill (Rally), the entity click
  (Hilt Smash), the summoned horse (Ride), and a projectile's flight (Magnetic Axe, Battlebind, until CLANS-218).
  `SkillsFeature` registers those. Say why in the class comment. Brute adds two: Colossus (velocity) and Bloodlust
  (kills credited by the damage log, which the `KILL` input, keyed on the vanilla killer, misses).

## Charges (Brute, CLANS-228)

- **A charge skill drops `ChargeSkill`**, which brings listener behaviour, and implements `ChargedSkill` instead, so
  it keeps its "charge" lore tag and loads `baseCharge` / `chargeIncreasePerLevel`.
- **The charge is a `Running` execution** that puts its `ChargeData` in `SkillInteraction.CHARGE` for the action bar,
  ticks it while the input is held, and acts on release. Mark the skill `isDelayedSkill()` so its cooldown starts when
  the release ends.
- **A charged projectile skill** (Flesh Hook) is a `ProjectileSkillInteraction` that overrides `fire` to stash the
  use's `ProjectileModifiers` change in the context and return `Running`; `tick` fires the volley with that change on
  release. Multishot, Pierce and Chain (which call `fire` from `start`) then work on a charge without touching the
  shared projectile classes.
- **A skill that needs to outlast its use and still be echoed** (Seismic Slam's landing, Threatening Shout's wave)
  returns a success from `start` and carries on from a background `TICK` or a scheduled task, since Echo does not
  recast a `Running` result.

## Warlock (CLANS-228)

- **An active toggle** (Soul Bonds) drops `ActiveToggleSkill` for `ActiveToggledSkill`, which keeps the start-cost
  config, the "used" message off and the use free of the per-second energy. The interaction toggles an actor-state
  flag on `DROP_ITEM`; a `TICK` background drains energy and turns it off with a reason when the warlock is silenced,
  levitated, stunned or in water, where the listener turned it off when the effect landed.
- **A prepared hit** (Leech) drops `PrepareSkill` for `PreparedSkill`, so it still skips the "used" message. The
  prepared flag is actor state; a `DAMAGE_DEALT_NORMAL` background consumes it.
- **A skill paid for in health** (Bloodshed, Clone, Blood Pact) refuses in `beforeCosts` through `HealthSacrifice`.
- **Blood Sphere** is a `ProjectileSkillInteraction`: the orb is an area effect, so it counts as already piercing,
  Multishot's orbs share what they have drained, and Chain jumps on a target's first drain.
- **What stays a listener**: Blood Barrier (the shield is on allies), Tormented Soil (damage to anyone in the soil),
  Clone (the clone mob's targeting, hits, relations and death) and Leech (the links involve other entities and break on
  their death, cleanse or quit).

## Bow passives, charges and projectiles (Ranger, CLANS-228)

- **A bow passive that marks its shots** (Longshot, Farshot, Sharpshooter, Barbed Arrows, Biotic Quiver, Heavy Arrows,
  Barrage) tracks each one as a `RangerShot` in `SkillProjectiles` from a background root on `BOW_SHOOT` (and
  `PROJECTILE_LAUNCH` for a thrown trident). The shot draws the trail and is done once it lands; `RangerShot.take`
  makes its hit count once. Nothing else keeps a map of projectiles.
- **A bow-draw charge** (Heavy Arrows, Barrage) extends `BowChargeInteraction`: a `Running` execution on `BOW_DRAW`
  that waits a second, then grows its `CHARGE` until the bow is let go. The skill implements `ChargedSkill` instead of
  `BowChargeSkill`, and shows `ChargeData.getActionBar(skill, running)`.
- **A sword charge** (Wolf's Pounce) is the same on `RIGHT_CLICK`, released when right click is let go.
- **State a skill keeps between uses** goes in `ActorStateStore`: `ActorKey.keptOnDeath` where the listener's map
  survived death (Sharpshooter's streak, Kinetics' charges, Storm Sphere's sphere), `ActorKey.of` otherwise.
- **Tri-Shot** is a `ProjectileSkillInteraction`, so Multishot adds tridents to the volley; each trident keeps its own
  hits, since they are thrown one at a time. Echo is excluded for every `PreparedArrowSkill`, Tri-Shot included.
- **What stays a listener:** Storm Sphere (the lightning's fire), Tether Shot (the bats' damage), Mark of the Wolf (an
  ally's hit on a marked enemy), Agility and Wolf's Fury (a swing that misses reaches no chain), Biotic Quiver (an
  arrow hitting an ally fires no damage event and has to be cancelled before it lands) and Kinetics (the flight toggle
  that is its second jump, and unequipping, which the tick no longer reaches).

## Cost

A damage event costs about 2.5 µs on interactions for an Assassin, against about 0.9 µs for the 80 damage handlers
on listeners (see the ADR's Performance section). Each role that moves takes its handlers off every damage event, so
porting is not a performance risk. Re-run `DamageInputTimingTest` with `BPVP_TIMINGS=1` if a role adds many background
roots on damage or ticks.

## Auditing gate methods

Read each skill's `canUse`, `shouldCancel*` and `activate` before porting it. Anything that **does** something (moves
the player, sends a message, spends a charge) goes in `beforeCosts` or `start`, in the same order. Anything that only
**refuses** becomes a start condition, or a `beforeCosts` fail if it messages the player. Note what you found in the
pull request.

## Global skills (CLANS-228)

Global skills moved for consistency; augments don't target them, so `SkillChainProvider` applies no override in the
global slot. The global slot's chain is offered whatever is held, like a passive's, and a global skill fires no use
event (Swim checks silence, its internal cooldown and its energy itself, as it did).

- **Break Fall** is damage taken at `HIGHEST`; **Level Field** is damage dealt at `LOW` and taken at `HIGHEST`, with a
  background tick every fifth tick for its action bar count; **Tranquility** is a tick every fifth tick.
- **Swim** has a root on `SNEAK_START` and one on `SNEAK_END`, since the listener ran on every sneak toggle.
- **Still a listener**, like Colossus: Energy Pool (`UpdateMaxEnergyEvent`) and Fast Recovery (`RegenerateEnergyEvent`),
  for which core has no input.

## What is left on listeners

Knight, Brute, Warlock, Ranger and the global skills moved entirely onto interactions in CLANS-228. Traits are not
skills in a build slot and keep their own listeners.

Mage moved entirely onto interactions in CLANS-228, with Meteor and Glacial Wall bound as overrides. What it added:

- **A charge** (Static Lazer, Pestilence, Block Toss) keeps a `ChargeData` under `CHARGE` in the running execution,
  which the charge bar reads, and fires on letting go. The class implements `ChargedSkill`.
- **A channel or charge that throws** overrides `fire` to keep the use's change to its modifiers in the context, and
  fires the `ProjectileVolley` from `tick` or on release (Blizzard, Inferno, Pestilence, Block Toss).
- **Mage toggles** (Arctic Armour, Immolate, Void) extend `MageToggle` and `MageToggleInteraction`: drop to toggle,
  the start cost through the energy stat, and a background tick that turns the toggle off on an interrupt. The class
  implements `ActiveToggledSkill`. A toggle is off after death, since its state is dropped.
- **Still a listener**, with a reason in the class comment: Ice Prison's shatter on death, and combustion for Molten
  Shield and Immolate (core has no input for either).

### Assassin

Every loaded Assassin skill runs on interactions: the CLANS-227 pilot (Leap, Blink, Flash, Backstab, Shocking Strikes,
Viper Strikes), CLANS-218 (Phantom Blade and the four bow skills), and CLANS-228 (Evade, Illusion, Excessive Force,
Sever, Slash, Combo Attack, Silencing Strikes, Recall, Smoke Bomb). Handlers left as listeners, each for an event core
has no input for: Sever's entity click, Evade's velocity, Excessive Force's knockback strength, Illusion's decoy
dying, and Smoke Bomb's interact, pickup, effect-expiry and death. Concussion was deprecated and not loaded; it was
deleted with the listener path. The trait Blur is not ported.
