# ADR 0001: Champions skills move onto the interaction system

- **Status:** Accepted
- **Date:** 2026-12-03
- **Issue:** CLANS-225 (initiative: Skill Augmentations, CLANS-207)
- **Spike:** branch `spike/CLANS-225-skills-on-interactions` (not merged)

## Decision

**Yes.** Champions skills move onto core's interaction system, one role at a time. An augment override becomes a
swap of one player's interaction node (CLANS-219). The base skill's code never runs for that player, so nothing has to
be muted.

The skill class stays where its config, numbers, description and tags live. Only its behaviour moves into an
`Interaction`. Skills that haven't moved yet keep working through the current listeners until their role migrates
(CLANS-227 pilot, CLANS-228 the rest).

## Context

Augments must be able to replace how a skill works for the one player who has the augment
([SKILL_AUGMENTS.md](../SKILL_AUGMENTS.md)). Today's skills make that hard:

- **Shared handlers.** There are 108 skill classes, and each is a singleton Bukkit listener. Together they have 261
  event and tick handlers. Every handler receives every event and filters by `getLevel(player) > 0`.
- **Per-player state in maps.** Each skill keeps its own per-player maps (`charging`, `active`, target maps), with
  hand-written cleanup on quit and death.
- **Duplicated level code.** Effective level is computed in two places, and the spike had to add a third.

Overriding one player's skill would mean a guard in every handler of every overridable skill. With interactions,
it means routing that player's input to a different node.

## The spike

Three skills were ported, chosen to cover the shapes the issue asked for:

| Shape | Skill | Port |
|---|---|---|
| Click active with a cooldown | Leap (Assassin, axe) | `LeapInteraction`: wall kick first, otherwise check cooldown, leap, start cooldown. |
| Channel or charge | Static Lazer (Mage, sword) | `StaticLazerInteraction`: returns `Running`. The charge lives in the context, and each tick charges, pauses or fires. Interrupts are checked every tick. |
| Listener-heavy passive | Barbed Arrows (Ranger, passive B) | `BarbedArrowsInteraction` on `DAMAGE_DEALT`. One interaction branches on projectile or melee. Mark expiry is checked lazily. |

What the spike added:

- **Core:** one `InteractionExecutor.processInput` overload that takes a chain and a nullable item. `ExecutionPipeline`
  no longer stores a null held item.
- **`SkillChainService`:** builds and caches one chain per skill slot from the player's active build. Its
  `override(player, skill, trigger, interaction)` swaps one player's node.
- **`SkillInteraction`:** the adapter base class. On the first run it computes the level, fires the use event and
  fixes the level for the rest of the execution.
- **`SkillInteractionUseEvent extends PlayerUseSkillEvent`:** keeps every existing gate.
- **`SkillInteractionListener`:** routes right clicks and damage, standing in for CLANS-226.
- **`Skill.interactionDriven`:** makes a ported skill's legacy handlers do nothing. `SkillListener` and
  `SkillActivationListener` skip ported skills.

To test an override coming from an item, the spike also adds a **Recoil Augment**. While a player holds an axe with
it socketed, Leap throws them backwards instead (`SkillChainService.overrideWhenSocketed` reads the held weapon's
sockets). The wall kick, cooldown and gates are unchanged.

It compiles, and the existing skill-listener tests pass. It was playtested on a standalone server: Leap (with the wall
kick) and Static Lazer work, after the fix for gap 14, and the Recoil Augment overrides Leap only while its axe is held. It was not load-tested, and full behaviour parity is still the
job of the CLANS-227 pilot.

## Findings: what fits

- **Routing doesn't care where a chain comes from.** `InputRouter.route(actorId, chain, input)` already takes any
  chain. Only the executor's entry point insisted on a held item, and that took one overload to fix. Everything
  downstream (pipeline, result handler, tracker, follow-ups) already accepted a null item.
- **Channels map onto `Running` cleanly.** The tracker ticks the interaction, the charge lives in the execution
  context, and `ActiveInteractionKey` stops a second cast while it runs. Repeated right clicks during the channel are
  consumed by the active chain. The per-player `charging` map and the `@UpdateEvent` loop go away.
- **Overrides really are a swap.** Swapping one player's node in `SkillChainService` means the base interaction is
  never called for them. There is no guard to write in the skill.
- **Existing gates survive.** Eight listeners outside the skills gate skill use through `PlayerUseSkillEvent` /
  `PlayerCanUseSkillEvent`: Clans safe zones, game start, game player interactions, CTF flag holder, quest
  conversations, Frenzy, stats and portable class. A subclass event keeps them all working without changing them. `SkillListener`'s disabled and
  impaired gates (with their messages) also run on it for free.

## Findings: gaps to close

Each gap is assigned to the subtask that should close it.

| # | Gap | Where it bit | Fix | Owner |
|---|---|---|---|---|
| 1 | No per-player chain source. `InteractionListener` only routes to the held item's chain. | All three | A chain-source registry in core that `InteractionListener` asks after the held item. The spike's separate listener is a stand-in. | CLANS-226 |
| 2 | One chain per **slot**, not per player. `RIGHT_CLICK` allows one root per chain, and sword, axe and bow skills all start on right click. | Leap, Static Lazer | The chain source returns the chain for the held weapon's slot, plus the passive chains. | CLANS-226 |
| 3 | Chains must be **stable instances**. The state manager keys running state by chain id, so a chain rebuilt per input drops a running channel. | Static Lazer | Cache chains per player and slot, and rebuild only when the slot's skill or override changes. | CLANS-226 |
| 4 | **Conditions run on every tick** of a `Running` interaction. A start gate like the use event would fire 20 times a second. | Static Lazer | Separate start conditions from sustain conditions in core. The spike gated on `FIRST_RUN` by hand. | CLANS-294 |
| 5 | **`CooldownInteraction` doesn't fit skills.** It can't do a success without a cooldown (wall kick), a cooldown that starts when a channel ends, a level-dependent energy cost (`getEnergyCost()` takes no actor), or the Champions cooldown options (cancellable, action-bar predicate, priority). | Leap, Static Lazer | Keep a `SkillInteraction` base with Champions cooldown semantics, routed through the stat lookup from CLANS-211. Don't stretch `CooldownInteraction`. | CLANS-227 |
| 6 | **`DAMAGE_DEALT` and `DAMAGE_TAKEN` fire at MONITOR** on our `DamageEvent`. Modifiers added there still apply, because `DamageEventProcessor` only resolves them after the event, in the finalizer. Two snags remain. `InputMeta.FINAL_DAMAGE` is read before the interaction adds its modifier, so it is stale for it. Other MONITOR listeners that read `getModifiedDamage()` may run before or after the skill's modifier. | Barbed Arrows | Nothing blocks skills. Optionally move the triggers to HIGHEST, so the triggers' own modifiers settle before any MONITOR reader runs. | CLANS-226 (minor) |
| 7 | **No actor-scoped state that outlives one execution.** Chain data dies when the chain ends, so marks, stacks and "last hit" still need a map. | Barbed Arrows | An actor scope in `InteractionContext`, or a store in `InteractionStateManager`, cleared on quit and death. | CLANS-295 |
| 8 | **Missing inputs.** Projectile launch and hit (`PROJECTILE_HIT` is still todo), bow draw and shoot, `DROP_ITEM` (still todo, and toggle skills activate on drop), `SPRINT_START` (todo), and a per-tick input for auras, toggles and delayed effects. `JUMP` **is** implemented now, unlike what the issue says. | Barbed Arrows (trail and fall-out message dropped) | Add the inputs. Projectile inputs feed CLANS-218. | CLANS-296 |
| 9 | **Interrupts lived in Bukkit listeners.** `ChannelSkill` cancelled channels on silence, stun, levitation and water by removing the player from its maps. | Static Lazer | They become sustain conditions (see 4). The spike checked them each tick. | CLANS-227 (on CLANS-294) |
| 10 | **UI reads skill-owned maps.** The charge action bar reads the skill's `charging` map, and the channel shield reads `ChannelSkill`. A ported channel shows neither. | Static Lazer | Read from the active interaction (context or `ActiveInteractionTracker`) instead. | CLANS-227 |
| 11 | **Behaviour hidden in gate methods.** Leap's wall kick runs inside `canUse`, so it fires even while Leap is on cooldown. Expect more of these. | Leap | Audit each skill's `canUse` / `shouldCancel*` while porting it. | CLANS-227 / CLANS-228 |
| 12 | **A third level calculation** was needed to give the interaction the real level, because `getLevel` is muted for ported skills. | All three | `SkillLevelService` first, so every path shares one calculation. | CLANS-209 |
| 13 | **Passives must not fire the use event.** They never did. Firing it on every hit would run the silence and safe-zone gates and their messages. | Barbed Arrows | Fire the use event for actives only (the spike does). | CLANS-227 |
| 14 | **A plugin silently gets its own interaction services.** `CoreServices` didn't expose `InteractionExecutor`, `ActiveInteractionTracker` or `InteractionStateManager`. They have `@Inject` constructors, so Dagger built Champions a second copy of each. Nothing ticks the second tracker, so a `Running` interaction never advances and its chain swallows every later click. Leap hid this, because it finishes on the click. | Static Lazer (found in playtest) | Expose all three through `CoreServices`. The spike does this. Add a test that a plugin component returns core's instances. | CLANS-283 (health) |
| 15 | **Plugins can't add socketables.** Core's socketable set is a closed Dagger multibinding, so only core's runes and gems get Imbuement Pedestal recipes. `SocketableRegistry` isn't in `CoreServices`, so a plugin's socketable can't be registered, and an item holding one loads with it as an unknown rune. The spike's Recoil Augment had to live in core for this reason. | Recoil Augment | Let a plugin register socketables with core: expose the registry through `CoreServices`, and have the pedestal recipes pick up socketables registered later. Augment definitions then live in Champions next to the skills they change. | CLANS-297 |

## Where behaviour is registered

In the spike, `SkillInteractionListener` ports every skill and registers every override (`chains.port(...)`,
`chains.overrideWhenSocketed(...)`). That was only a convenient place that runs at startup. The real system has no
registration calls at all: Dagger collects two sets.

- **A skill's behaviour is bound with the skill.** Each interaction class has an `@Inject` constructor for what it
  uses and states its own skill and trigger. Each role's module binds it with `@Binds @IntoSet SkillInteraction<?>`.
  The trigger lives on the interaction because it can't be worked out from the slot: weapon skills start on right
  click, drop or left click, and passives on damage, the bow or ticks.
- **An override is bound with its augment.** Each override augment states which skill (skill-specific) or which tag
  (generic) it changes and supplies the replacement, bound with `@Binds @IntoSet SkillOverride`. A skill can't own its
  overrides: it would have to know every augment that rewrites it, and a generic override like Multishot applies to
  many skills.
- **`SkillChainService` takes both sets** in its constructor. A skill runs as an interaction exactly when one is bound
  for it, which replaces the spike's `interactionDriven` flag. Adding a skill port or an augment is a new class and one
  binding, with no edits to the skill, the router or the listener.

`SkillInteraction` reads the level through `SkillChainService` today, so `SkillChainService` taking the set of
interactions would be a dependency cycle. Moving the level calculation to `SkillLevelService` (CLANS-209) breaks it.

## Performance

Measured on the Assassin pilot (CLANS-227) with `DamageInputTimingTest` in core, which is opt-in:
`BPVP_TIMINGS=1 ./gradlew :core:test --tests '*DamageInputTimingTest'`. It times one damage event, after warming up,
on MockBukkit with events going to no listener and a client lookup that costs what a real one does.

| Path | Per damage event |
|---|---|
| Skills on listeners: 80 damage handlers, each returning early unless the damager has the skill | ~0.9 µs |
| Skills on interactions, before the CLANS-227 fixes | ~6.5 µs |
| Skills on interactions, after them | ~2.5 µs |

The interaction side is an Assassin with two damage passives and Blink's background chain. It receives the hit at
four priorities (LOW to HIGHEST) as both the damager and the damagee, which is eight dispatches, three of which run a
skill.

- **What CLANS-227 fixed.** About 60% of the time went on finding out that nothing matched. Each dispatch walked
  every actor chain's node tree to see whether it bound the input, and built an actor (a client lookup) before
  routing. A chain now keeps the set of inputs it binds until a chain changes shape, and the actor is built only
  once routing finds something to run.
- **What is left** is core's bookkeeping per execution: a state and a context (hash maps) per hit, routing, and
  recording completion. There is no single hotspot left. Reusing states instead of allocating them per hit is the
  next lever, if it ever matters.
- **What it means.** The interaction path costs about 1.6 µs more per hit than the listener path. A busy fight of
  500 hits a second adds under a millisecond per second of server time. The listener figure is a lower
  bound (direct calls; Paper's event executors add a little per handler) and stays while other roles are still on
  listeners. Each role that moves takes its handlers off every damage event, so the gap shrinks as CLANS-228
  progresses.
- `MultipleTargets` still creates and removes a state per passive root per hit. It shows in the profile as a small
  share of the remaining time, not as a problem.

## Consequences

- **CLANS-219** is a node swap per player, through the chain source. It no longer needs the per-player guard
  approach. Overrides are bound per augment into a `SkillOverride` set, and resolved from the held weapon's and
  armour's sockets.
- **CLANS-226** takes gaps 1-3 (6 is optional), and should build on the executor overload from the spike.
  Done: core's `InteractionDispatcher` offers every input to the item's chain and to the chains of the registered
  `ActorChainProvider`s, and Champions' `SkillChainProvider` builds one cached chain per slot from the build
  (`ActorChainCache` keeps instances stable and cancels a replaced chain's running state). Precedence: inputs that
  allow several roots (damage, kills, projectile hits, ticks) reach every chain; any other input goes to an actor
  chain that is already busy and binds it, else the item's chain, else the actor chains in order. An actor chain is
  only offered inputs it binds, so a channel never swallows an unrelated click. Hold inputs stay item-only.
  It needs CLANS-283 (gap 14) first, or any channel it ports won't tick.
- **CLANS-294, CLANS-295 and CLANS-296** were split out of CLANS-226 for gaps 4, 7 and 8: start and sustain
  conditions, actor-scoped state, and the missing inputs. Each is a core change that can land on its own, and all
  three block CLANS-227. Projectile inputs (CLANS-296) also block CLANS-218.
- **CLANS-227** builds the real adapter (gaps 5, 9, 10, 13), ports one role, and replaces the spike's
  `interactionDriven` flag with the real switch between the legacy and interaction paths: the set of bound
  `SkillInteraction`s.
- **CLANS-218** gives projectile skills one launch path built on the new projectile inputs.
- **CLANS-297** takes gap 15. It blocks CLANS-212 and CLANS-214, so augment definitions can live in Champions and
  still socket at the pedestal.
- **CLANS-209** should land before CLANS-227, so the adapter reads one level calculation and `SkillChainService` can
  take the bound interactions without a dependency cycle.
- **Risk:** migrating 108 skills will cause behaviour regressions. Each role needs a playtest before the next one
  moves. Running state is lost when a player's chain is swapped (an override applied mid-channel cancels it), which
  is acceptable.

## Alternatives considered

- **No: keep the listeners and add a per-player guard.** Every handler of every overridable skill would check "is
  this player overridden?", and every skill would keep its own state maps. It is less work now, but it multiplies with
  each override and leaves the duplicated level and state code in place. Rejected.
- **Bridge only: route through interactions and still call the legacy `activate`.** This gives the swap for actives,
  but passives and tick loops stay as global listeners that still need guards. It is usable as a short step inside a
  role's migration, but not as the end state.
