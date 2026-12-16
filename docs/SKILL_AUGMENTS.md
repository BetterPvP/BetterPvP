# Skill Augments

Augment Crystals are socketed into weapons and armour to change Champions skills. This doc sets the rules every
augment subtask (CLANS-207 and its children) builds on, and lists the augments that ship at launch.

In code an augment is a `SkillAugment` and its item is an *Augment Crystal*. `StatAugmentation` is a different,
older system and is not touched.

## Settled before this doc

These were decided on CLANS-207 and are repeated here so this doc stands on its own.

- Augments use the same sockets as runes (`SocketableContainerComponent`), so Attunement rolls how many an item can
  hold (up to 4). An item may hold several copies of the same augment. Runes stay unique.
- Socketing is permanent. The crystal is used up, and nothing can be removed.
- Bonus levels can take a skill past its `maxLevel`, with no cap. Floors keep the numbers sane (see
  [Floors](#floors)).
- Each augment has a **base rarity**. Each tier above I moves it up one rarity step. No tier ever climbs to Mythical,
  so an augment has at most `LEGENDARY - base + 1` tiers. Only a single-tier skill-specific override may be Mythical
  from the start (CLANS-300); rerolls never give one, so Mythical crystals only drop.
- Only level and stat augments have tiers. Every behaviour override, generic or skill-specific, has a single tier.
- A behaviour override changes the skill only for the player who has it. Everyone else keeps the normal skill. At
  most one override applies to a skill for a player.
- Skill level comes from `SkillLevelService`, which adds up the registered `SkillLevelModifier`s (CLANS-209).

## Kinds of augment

| Kind | What it does | Stacks with copies of itself |
|---|---|---|
| **Level** | Adds levels to the skills it targets. | Yes, adds up. |
| **Stat** | Changes one number of the skills it targets: cooldown, energy, damage, duration or radius. | Yes (see [Stacking](#stacking)). |
| **Behaviour override, generic** | Changes how *every* targeted skill that has a tag works, e.g. Multishot for `PROJECTILE` skills. | No. |
| **Behaviour override, skill-specific** | Rewrites one named skill. | No. |

An augment with nothing to affect does nothing. For example, Multishot on a sword whose equipped sword skill is not a
projectile does nothing, and Fire Blast's override does nothing while you play another role. Its lore line shows it as
*Inactive*. Sockets are kept anyway, because builds change and socketing is permanent.

## Targeting

Every augment has one **target**. The target decides which items accept the crystal and which skills it affects.

| Target | Accepted on | Affects |
|---|---|---|
| `SWORD` | Swords | The equipped `SWORD` skill |
| `AXE` | Axes | The equipped `AXE` skill |
| `BOW` | Bows and crossbows | The equipped `BOW` skill |
| `ACTIVE` | Any sword, axe, bow or crossbow | The equipped skill of that weapon's type |
| `PASSIVE` | Any armour piece | Both equipped passives (`PASSIVE_A` and `PASSIVE_B`) |
| `ANY` | Any weapon or armour piece | On a weapon, as `ACTIVE`. On armour, as `PASSIVE`. |
| `SKILL:<role>.<skill>` | An item that can use that skill: a weapon of its `SkillType`, or that role's armour for a passive | That one skill |

A weapon's type comes from `SkillWeapons.getTypeFrom` (the standard, booster, power, ancient, crude and rustic
swords and axes, plus bows and crossbows). Weapons it doesn't recognise, such as legendaries, take no Augment
Crystals at launch. `GLOBAL` skills and traits are never targeted.

**Only where it can do something.** The Imbuement Pedestal also refuses a crystal that couldn't change any skill the
item is used with (`champions.augment.socket.no_skill`). This is judged by the kind of item, not the holder's build,
because the item outlives the build: a weapon counts every skill of its weapon type on every role, an armour piece
every passive of its role. The augment must apply to one of them (target and requirement), and a behaviour override
must also have an implementation bound and rewrite the skill's own behaviour (`SkillAugment.rewrites`). So Multishot
goes on swords (Phantom Blade) and bows (the assassin's prepared arrows) but not on axes, and a skill-specific override
whose behaviour isn't written yet goes nowhere. `AugmentUsability` decides it.

**When augments apply:**

- **Weapon crystals** apply only while that weapon is in your main hand. This is the same check that boosters use,
  `SkillWeapons.isHolding`. Switching weapons switches which crystals count.
- **Armour crystals** apply from every armour piece you are wearing, added together.
- **Values are fixed when a skill activates.** Anything that keeps going afterwards uses the values it started with:
  an orb in flight, a field on the ground, a buff with a duration. Swapping weapons mid-flight doesn't change it.
  Passives with no activation, such as on-hit effects, read the current values every time.

**In code (CLANS-215).** `AugmentResolver.getAugments(player, skill)` returns the `AugmentContext` for one skill:
the crystals read as above, kept only when the augment is enabled, its predicate matches the skill and the skill is
in the player's active build, with copies of the same tier merged. Its helpers follow [Stacking](#stacking):
`bonusLevels()`, `increaseMultiplier(value)`, `reductionMultiplier(value)` and `overrides()`. Results are cached per
player and skill, and cleared by `SkillChainProvider`'s invalidation (build, role, skill (de)equip, held item, armour
and socket changes), which the resolver hears as a `SkillChainListener`, so the level, stat and override code all see
the same set.

## Override conflicts

Only one behaviour override can apply to a skill at once. Conflicts are settled like this:

1. **One override per item.** The Imbuement Pedestal refuses a second behaviour override on an item that already
   has one, even another copy of the same override. Level and stat augments are unaffected. A weapon only feeds one
   skill, so weapons can never have a conflict after this rule.
2. **Across armour pieces** (each piece can hold one override), the winner for each passive skill is picked by, in
   order:
   1. skill-specific beats generic;
   2. higher rarity beats lower;
   3. slot order: helmet, then chestplate, then leggings, then boots.

   Losing overrides do nothing, and their lore line says which augment beat them (*Overridden by Ambush*).

An override augment that has no implementation yet doesn't count, so it never blocks one that does. Nor does one
that doesn't rewrite the skill's own behaviour (`SkillAugment.rewrites`, such as Multishot on a skill that fires no
projectile).

## Behaviour overrides in code (CLANS-219)

Skills are singletons shared by every player, so an override never switches anything off. It changes one player's
**chain** instead ([ADR 0001](adr/0001-champions-skills-on-interactions.md)): the player with the augment gets a
different node for the skill's slot, and the skill's own interaction is never offered their inputs.

- **The augment** says which skills its override rewrites and what it does to their numbers, as plain data on the
  catalogue entry: `.rewrites((skill, own) -> ...)`, given the skill's own behaviour, narrows its target and
  requirement to the skills its behaviour can change (a projectile for Multishot), and `.overrideStats(...)`
  (`OverrideStats`) holds its own numbers, such as Multishot's ×1.2 cooldown. A skill-specific override only ever
  rewrites its own skills. Neither needs the override's behaviour, which is built from interactions that read those
  numbers.
- **`SkillOverride`** is what an override augment does, one bound per augment: `@Binds @IntoSet SkillOverride`, or
  `@Provides @IntoSet` with `SkillOverride.ofSkill(...)` (skill-specific) or `SkillOverride.wrapping(...)` (generic).
  A replacement that needs services is built by its nested `@AssistedFactory`: the provider injects the factory and
  passes it the behaviour it rewrites and the tier's values, so it never takes the replacement's services itself.
  It names its augment id and builds the replacement for a skill and tier. It must replace every skill its augment
  rewrites: the chain fails loudly if it can't, since the choice is already made (`SkillAugmentBindingsTest` checks
  it for every skill and tier). The replacement is built once per skill, override and
  tier, then reused, so a player who keeps the same crystal keeps their chain.
- **Skill-specific** replacements extend `SkillInteraction` and rewrite the skill. **Generic** ones extend
  `WrappingSkillInteraction`, which by default does exactly what the wrapped skill does (its conditions, hooks and
  background included) and overrides only what it changes. Either way the use event, gates, costs, level, config and
  stat lookup are the skill's, so level and stat augments still apply.
- **`OverrideChoice`** picks the winner as in [Override conflicts](#override-conflicts), from plain data only:
  `AugmentResolver` (held weapon for actives, worn armour for passives), each augment's `rewrites` and whether it is
  implemented, and the skill's own behaviour. `AugmentSkillOverrides`, the `SkillChainOverride` that
  `SkillChainProvider` asks when it builds a player's chains, returns the winner's replacement;
  `OverrideStatModifier` applies the winner's numbers, and `getWinner(player, skill)` names it in lore. All three
  follow the one choice, so the numbers always belong to the override that runs.
- **Switching over** is a chain rebuild: a held item, armour, socket, build or role change makes `SkillChainProvider`
  ask again, and a slot whose behaviour changed gets a new chain while the old one's running execution is cancelled
  (its `end` runs), mid-channel or mid-toggle included.
- Only skills on the interaction system can be overridden. A skill still on listeners would run its handlers beside
  the replacement, so its overrides do nothing until its role is ported.

## First wave of behaviour augments (CLANS-220)

Only skills on interactions can be overridden, so the first wave covers the ported Assassin and Knight skills and
every skill the generic overrides can wrap. Each is a `SkillOverride`; skill-specific ones are bound in their role's
module (`AssassinOverrides`, `KnightOverrides`, `BruteOverrides`, `WarlockOverrides`), generic ones in `GenericOverrides`. An override's own numbers (Multishot's ×1.2 cooldown,
Shadowstep's +2 s, Concentrated's radius) are `SkillOverride.stat` changes, read through the stat lookup by
`OverrideStatModifier` for the player the override applies to, so they show in costs and descriptions too.

| Augment | How |
|---|---|
| Shadowstep | `ShadowstepInteraction` rewrites Blink: lands behind the enemy in sight within Blink's range, facing them, else a normal blink. No De-Blink, so Blink's suffocation handler is gone too. |
| Ambush | `AmbushInteraction` is Backstab with a wider arc behind the target. |
| Juggernaut | `JuggernautInteraction` rewrites Bulls Charge: the first enemy hit while charging isn't slowed but carried in front of the knight for up to `carry` seconds, the charge's knockback guard held throughout. Driving them into a solid block hits them again for the pick-up hit's damage, stuns them for `stun` seconds and ends the carry. |
| Boomerang | `BoomerangInteraction` throws a `BoomerangAxeProjectile` through Magnetic Axe's own throw (placeholder, return, guards): it flies 16 blocks out through enemies, then back, hitting each enemy once each way at `damage` of the axe's damage. A block turns it back early. |
| Maelstrom | `MaelstromInteraction` rewrites Whirlwind Sword as a `channel`-second channel: every `pulse` seconds it pulls the enemies around the brute in for `damage` of Whirlwind Sword's damage, through Whirlwind Sword's own pull. The brute has Slowness II while channelling; releasing the sword, or a channel interrupt, ends it early. |
| Grappling Hook | `GrapplingHookInteraction` is Flesh Hook (same charge, throw, cooldown and projectile augments) where the hook pulls the brute to what it hits: an enemy it catches still takes Flesh Hook's damage, a block takes none. The brute takes no fall damage until they next land. |
| Crimson Tide | `CrimsonTideInteraction` is Blood Sphere whose orb follows the crosshair for as long as the launch click stays held (it aims a little past the orb along the line of sight, so the orb keeps moving forward). Letting go ends the steering for good; the next click then recalls the orb instantly instead of waiting for it to drift back, at no cost. |
| Blood Pact | `BloodPactInteraction` is Bloodshed, and the health it sacrifices is also dealt as magic damage at `damage` of it, split evenly between the enemies in Bloodshed's radius. With no enemy there it deals nothing. |
| Multishot | Adds 2 projectiles to whatever the skill fires (TriShot-style skills fire 5), over the wider of its cone and the skill's own. The projectiles of one use share their hits (`ProjectileModifiers.sharedHits`), so a target is hit by at most one. |
| Pierce | Adds pierces, each pass at reduced damage. It doesn't target skills whose projectiles already pass through everything (`piercesEveryTarget`, e.g. Phantom Blade). |
| Chain | After a hit, `ProjectileChain` jumps to the nearest enemy not yet hit, at reduced damage per jump. |
| Echo | `EchoInteraction` casts the skill again after the delay, free. A projectile skill fires again in its first aim with weaker projectiles; any other skill casts again where the caster is, with damage, healing and duration scaled for the whole recast. The recast is marked in `CastScope`, and a skill that hits on later ticks (Fissure, Threatening Shout, Clone's attacks) captures the scope when it starts and runs that work inside it. |
| Concentrated | `ConcentratedInteraction` keeps the skill's behaviour; its stat change shrinks the radius and raises damage and healing. |

**Unimplemented overrides are gated.** A behaviour override augment with no `SkillOverride` bound for its id (the
skills of roles not yet on interactions: Cluster Bomb, Wildfire) is registered but not implemented
(`SkillAugmentRegistry.implementedBy`), so it is not
obtainable: the 3-to-1 reroll never gives or upgrades it, and the Imbuement Pedestal refuses it
(`champions.augment.socket.unimplemented`). `/augments` still gives it, with a warning. Binding its override in the
role's migration (CLANS-228) un-gates it with nothing else to change.

The projectile augments are `ProjectileOverride`s: the skill's own behaviour, firing through
`ProjectileSkillInteraction.fire` with a change to the use's `ProjectileModifiers`. A projectile skill applies
pierces, chains and shared hits in its projectile; Phantom Blade does chains and shared hits.

## Charges and cooldown hooks (CLANS-298)

Shared mechanics for the second wave of overrides, in `champions.skills.charges`:

- **Extra charges.** `ChargeOverrides.extraCharges(augmentId, chargesFactory)` gives a cooldown skill the augment's
  `charges` uses (declare `.value(CHARGES, 2)`, `.rewrites(ChargeOverrides::takesExtraCharges)` and
  `.overrideStats(EXTRA_CHARGES)`). Each use pays a charge through `SkillCharges`; the skill's own
  cooldown, started through `SkillCosts` with its floor, is the recharge of the next charge, and one comes back each
  cooldown. The action bar shows one square per charge and the time to the next. Charges are refilled on death. Not for
  delayed cooldowns or prepared arrows, whose cooldown starts later: a rewrite of those calls `SkillCharges.pay` itself.
- **Charge cap.** `ChargeOverrides.raiseChargeCap(augmentId, skill...)` adds the augment's `charges` to a skill that keeps
  charges of its own. Flash, Swordsmanship and Deflection read their maximum through the `CHARGES` stat for this.
- **Cooldown hooks.** `SkillCooldowns` takes time off a cooldown (`reduce` by seconds, `reduceByFraction` of the full
  cooldown), ends it (`reset`, which gives one charge back on a skill with charges) or `makeReady`s it (resets it and
  fills its charges, `SkillCharges` or the skill's own through `RefillableCharges`). Each takes the skill, or a slot of
  the player's build (`SkillType.AXE` for "your axe skill").

## Assassin second wave (CLANS-299)

Single-tier skill-specific overrides, bound in `AssassinOverrides` and built on the CLANS-298 hooks. Rewind and
Vanishing Act are Mythical: the reroll never gives a Mythical, so they come only from drops and the Mythical
unidentified augment.

| Id | Name | Rewrites | Base | How | Drop | Reroll |
|---|---|---|---|---|---|---|
| `twin-edge` | Twin Edge | Assassin · Sever (sword) | L | `ChargeOverrides.extraCharges`: Sever holds 2 charges. | 10 | 10 |
| `frenzy` | Frenzy | Assassin · Slash (sword) | L | `FrenzyInteraction` is Slash whose per-hit cooldown cut also comes from any damage the assassin deals (arrows, other skills), not only melee hits and Slash's own. Damage over time (poison, wither, fire, bleed) doesn't count. | 10 | 10 |
| `bounding` | Bounding | Assassin · Leap (axe) | L | `ChargeOverrides.extraCharges`: Leap holds 3 charges. A wall kick still spends none. | 10 | 10 |
| `springheel` | Springheel | Assassin · Leap (axe) | L | `SpringheelInteraction` is Leap launching 50% faster. Wall kicks are Leap's own. | 10 | 10 |
| `second-chance` | Second Chance | Assassin · Recall (passive A) | L | `ChargeOverrides.extraCharges`: Recall holds 2 charges, so it can be used twice before its cooldown. | 10 | 10 |
| `rewind` | Rewind | Assassin · Recall (passive A) | M | `AxeReadyInteraction` is Recall followed by `SkillCooldowns.makeReady(player, SkillType.AXE)`: the axe skill's cooldown resets, or its charges refill. | 2 | 2 |
| `vanishing-act` | Vanishing Act | Assassin · Smoke Bomb (passive A) | M | `AxeReadyInteraction` is Smoke Bomb followed by the same `makeReady`. | 2 | 2 |

## Knight and Brute second wave (CLANS-300)

Single-tier skill-specific overrides, bound in `KnightOverrides` and `BruteOverrides`.

| Augment | Skill | Rarity | What it does |
|---|---|---|---|
| Shockwave | Hilt Smash | Legendary | A landed smash sends a `radius` (3) block shockwave from the enemy hit: every other enemy in it takes `damage` (50%) of the smash's damage and is knocked away. |
| Overcharge | Swordsmanship or Deflection | Legendary | One crystal for either Knight Passive A: `ChargeOverrides.raiseChargeCap`, +`charges` (1). The catalogue names the second skill with `orSkill(...)`. |
| Headhunter | Skullsplitter | Mythical | The axe pierces up to `enemies` (2) enemies; once one throw has hit that many, `SkillCooldowns.reset`. |
| Aftershock | Seismic Slam | Mythical | The fall bonus per 10 blocks (and its cap) ×`fall-damage-multiplier` (2); each enemy the landing hits takes `cooldown-per-hit` (25%) of the full cooldown off. |
| Rampage | Takedown | Legendary | Lunge velocity +`velocity-increase` (35%); the lunge takes down every enemy it meets, each once, until landing; its first hit takes `cooldown-on-hit` (50%) of the full cooldown off. |
| Bellow | Threatening Shout | Legendary | The skill's own behaviour with `RADIUS` ×`radius-multiplier` (1.5). |

Seismic Slam and Takedown expose small hooks (`slammed`, `fallBonusMultiplier`; `velocityStrength`, `canHit`,
`collide`) that Aftershock and Rampage override, so the leap, dive and lunge stay the skills' own code.

## Warlock third wave (CLANS-304)

Single-tier skill-specific overrides, bound in `WarlockOverrides`.

| Augment | Skill | Rarity | What it does |
|---|---|---|---|
| Hemorrhage | Leech | Legendary | `HemorrhageInteraction` is Leech with its own prepared hit: after Leech's links, every enemy the tether reached from the target chains on to the nearest untethered enemy within `range` (4) blocks of it. |
| Martyr | Blood Barrier | Mythical | `MartyrInteraction` raises Blood Barrier's barrier with Martyr shields. Each counts what it takes off; when one breaks on its last hit, everyone that cast covered is healed by what that shield absorbed. A shield that times out heals nobody. |
| Twin Shade | Clone | Mythical | `TwinShadeInteraction` is a `ChargesInteraction`: `charges` (2) uses, one back each cooldown, and up to that many clones out at once, each with its own lifetime. |
| Chain of Souls | Soul Bonds | Epic | `ChainOfSoulsInteraction` feeds 1 + `allies` (1) allies each pulse: the most hurt, then the next, each from whoever is healthiest by then. Nobody is fed twice in a pulse or fed right after giving. |

Blood Barrier has no single barrier that breaks (it hands each player a shield of a few hits), and Soul Bonds keeps no
fixed set of links (it moves health from the healthiest to the most hurt in its radius). Martyr and Chain of Souls
read the ticket's "break" and "link" that way.

## Knight third wave (CLANS-305)

Single-tier skill-specific overrides, bound in `KnightOverrides`.

| Augment | Skill | Rarity | What it does |
|---|---|---|---|
| Counterstrike | Riposte | Mythical | `CounterstrikeInteraction`: when the channel ends marked `PARRIED`, `SkillCooldowns.makeReady(player, SkillType.AXE)`. A failed or interrupted riposte makes nothing ready. |
| Phalanx | Defensive Stance | Mythical | While the stance channels, allies (`UtilEntity.isEntityFriendly`) within `range` (4) blocks behind the knight, in the half-space opposite their horizontal facing, take `damage-reduction` (30%) less damage. `DefensiveStanceInteraction` keeps the guards and hears the allies' hits as a listener; the best guard counts, once. |
| Bash | Shield Smash | Legendary | Each enemy the smash knocks away is watched for 15 ticks; if in one tick they move less than 0.1 blocks the way they were knocked while a solid block is right ahead of them (feet or body), they get the game's stun for `stun` (1s). Position, not velocity, because the server does not see a player's velocity. |
| Iron Will | Fortitude | Epic | Below `health-threshold` (30%) of max health, each Fortitude step heals ×`heal-multiplier` (2), so the damage heals back twice as fast; the total is still what the hit left to heal. |

## Stacking

All modifiers on a skill are applied in this order, then the floors:

1. **Level.** Effective level = build level + booster weapon + boost effects + level augments (all added). Skill
   formulas are extended past `maxLevel` at the same per-level rate. Passive Mastery is the only thing that raises a
   passive that has no toggle. Boosters still skip those passives, as they do today.
2. **Stat increases** (damage, duration, radius, Concentrated's bonus): add the percentages from every copy, then
   multiply once. `value × (1 + Σ increase)`.
3. **Stat reductions** (cooldown, energy cost): each copy multiplies separately. `value × Π(1 − reduction)`. Four
   −20% copies give ×0.41, not ×0.20, so stacking pays off less and less but never runs away.
4. **The override's own multipliers** (for example Multishot's +20% cooldown) are applied last, as separate
   multipliers.
5. **[Floors](#floors).**

Worked example: Fire Blast at build level 5 on a booster axe, with a +2 Axe Mastery and two Swiftness III (−16%)
crystals. Level = 5 + 1 + 2 = 8. Cooldown = `cooldown(8) × 0.84 × 0.84`, then the floor.

### Floors

Configurable under `augments.floors` in `augments.yml`.

| Number | Floor |
|---|---|
| Cooldown | 0.1 s |
| Energy cost, energy per second | 0 |
| Duration | 0 s |
| Radius, range | 0.5 blocks |
| Damage, healing | 0 |
| Counts (targets, jumps, projectiles) | Rounded down, never below 0 |

## Tiers and rarity

`rarity(tier) = base rarity + (tier − 1)`, up to Legendary. The tiers in the catalogue below already respect that
limit.

A single-tier augment may instead be based at Mythical (Rewind, Vanishing Act); tiers never climb into it.

**Single-tier overrides.** Behaviour overrides have one tier for now. The ones that used to have several kept only
their old top tier: its values, at its rarity (the old base rarity plus one step per dropped tier). They are marked
`formerTiers` where they are defined, which keeps old crystals and sockets working:

- A crystal or socket saved at a dropped tier (`champions:multishot_2`, `champions:multishot_3_crystal`) loads as
  the single tier, through key aliases in core's `SocketableRegistry` and `ItemRegistry`. It is saved under the new
  key from then on.
- The single tier reads its values from the old top tier's path in `augments.yml` (`multishot.tiers.3.*`), so
  values tuned there carry over.
- `/augmentsockets` still takes an old tier number for these and treats it as the single tier.

**Tier roll on drop.** A drop first picks an augment by drop weight. It then rolls a tier from the weights below,
using only the tiers that augment has, and rescales those weights to 100%:

| Tier | I | II | III | IV | V |
|---|---|---|---|---|---|
| Weight | 100 | 30 | 8 | 2 | 0.5 |

## Launch catalogue

The catalogue below is the launch design. In code each class's augments are plain data in its `<Class>Augments`
class (their ids and `all()`), which the class's module binds once into the catalogue with `@ElementsIntoSet`; the
generic ones are `GenericAugments`, bound by `AugmentsModule`. [augments.md](augments.md), generated from them, lists
every augment as it is in code.

26 augments. The Drop column guides the drop tables, which are set by hand: the game has no drop weight. Every
value and the reroll weight live in `augments.yml` and can be tuned without code.

Abbreviations: C Common, U Uncommon, R Rare, E Epic, L Legendary.

### Level augments

| Id | Name | Base | Tiers | Target | Per tier | Drop | Reroll |
|---|---|---|---|---|---|---|---|
| `sword-mastery` | Sword Mastery | U | 2 (U, R) | `SWORD` | +1 / +2 levels | 60 | 60 |
| `axe-mastery` | Axe Mastery | U | 2 (U, R) | `AXE` | +1 / +2 levels | 60 | 60 |
| `bow-mastery` | Bow Mastery | U | 2 (U, R) | `BOW` | +1 / +2 levels | 60 | 60 |
| `passive-mastery` | Passive Mastery | E | 1 (E) | `PASSIVE` | +1 level to both passives | 25 | 30 |

### Stat augments

| Id | Name | Base | Tiers | Target | Per tier | Drop | Reroll |
|---|---|---|---|---|---|---|---|
| `swiftness` | Swiftness | C | 4 (C–E) | `ANY` | −8 / −12 / −16 / −20% cooldown | 90 | 80 |
| `efficiency` | Efficiency | C | 4 (C–E) | `ANY` | −10 / −15 / −20 / −25% energy cost | 90 | 80 |
| `potency` | Potency | U | 3 (U–E) | `ANY` | +6 / +10 / +15% damage | 80 | 75 |
| `persistence` | Persistence | C | 3 (C–R) | `ANY` | +10 / +20 / +30% duration | 80 | 75 |
| `expanse` | Expanse | C | 3 (C–R) | `ANY`, `AREA` skills | +10 / +15 / +20% radius | 70 | 65 |

### Generic behaviour overrides

All of these go on weapons (`ACTIVE`) and need the tag named. CLANS-210 owns the final tag lists. The launch
candidates are listed so the effects can be judged against real skills.

| Id | Name | Base | Tiers | Needs | Behaviour per tier | Drop | Reroll |
|---|---|---|---|---|---|---|---|
| `multishot` | Multishot | L | 1 (was 3) | `PROJECTILE` | Fires 3 projectiles in a 15° fan, each doing 70% damage. A target is hit by at most one of them. Cooldown ×1.2. On "next arrow" bow skills, all 3 arrows carry the effect. The extra arrows use no ammo. | 30 | 35 |
| `pierce` | Pierce | E | 1 (was 2) | `PROJECTILE` | The projectile passes through 2 enemies before it stops or bursts. Each pass does 80% damage. | 35 | 40 |
| `chain` | Chain | L | 1 (was 3) | `PROJECTILE` | On hit, the effect jumps to the nearest enemy within 6 blocks that it hasn't hit yet, 3 times, at 70% strength per jump. | 30 | 35 |
| `echo` | Echo | L | 1 (was 2) | Cooldown skill, not toggle, channel or movement | 1 s after casting, the skill casts again from where it was first cast and in the same direction, at 60% strength. No energy cost. Cooldown ×1.25. | 15 | 20 |
| `concentrated` | Concentrated | L | 1 (was 3) | `AREA` | Radius ×0.65. Damage and effect strength +45%. | 35 | 40 |

Launch tag candidates (weapon skills only):

- **`PROJECTILE`:** Battlebind, Blizzard, Blood Sphere, Explosive Arrow, Fire Blast, Flesh Hook, Glacial Blade,
  Ice Prison, Inferno, Levitating Shot, Lightning Orb, Magnetic Axe, Mark of the Wolf, Marked for Death,
  Napalm Arrow, Pestilence, Phantom Blade, Roped Arrow, Silencing Arrow, Skullsplitter, Smoke Arrow, Storm Sphere,
  Tether Shot, Toxic Arrow, Tri Shot, Wind Dagger.
- **`AREA`:** Fire Blast, Lightning Orb, Ice Prison, Seismic Slam, Whirlwind Sword, Explosive Arrow, Napalm Arrow,
  Storm Sphere, Blood Sphere, Bloodshed, Defensive Aura, Battle Taunt, Threatening Shout.

### Skill-specific overrides

Two per role, all single-tier. One of each pair was designed as the Legendary meant to define a build.

| Id | Name | Rewrites | Base | Tiers | Behaviour per tier | Drop | Reroll |
|---|---|---|---|---|---|---|---|
| `shadowstep` | Shadowstep | Assassin · Blink (axe) | L | 1 | Blink teleports you behind the enemy you are looking at within Blink's range, facing them. With no enemy in sight it is a normal Blink. No De-Blink. Cooldown +2 s. | 6 | 10 |
| `ambush` | Ambush | Assassin · Backstab (passive B) | L | 1 (was 2) | Backstab also counts hits from the side: the arc grows to 180° behind the target. | 20 | 20 |
| `maelstrom` | Maelstrom | Brute · Whirlwind Sword (sword) | L | 1 | Whirlwind Sword becomes a 3 s channel. Every 0.5 s it pulls enemies in and does 40% of the normal damage. You are slowed while channelling. | 6 | 10 |
| `grappling-hook` | Grappling Hook | Brute · Flesh Hook (sword) | E | 1 | The hook pulls *you* to the enemy or block it hits, instead of pulling the enemy to you. It does no damage when it hits a block. | 20 | 20 |
| `juggernaut` | Juggernaut | Knight · Bulls Charge (axe) | L | 1 | The first enemy you hit is carried with you for up to 2 s. If you hit a wall while carrying them, they take the hit damage again and are stunned for 1 s. | 6 | 10 |
| `boomerang` | Boomerang | Knight · Magnetic Axe (axe) | L | 1 (was 3) | The axe flies out to full range in a curve and comes back. It hits each enemy on the way out and again on the way back, at 90% damage. | 20 | 20 |
| `meteor` | Meteor | Mage · Fire Blast (axe) | L | 1 | Calls a fireball down onto the block you are looking at (within 30 blocks). It lands after 1 s. Radius ×1.5, damage +25%. | 6 | 10 |
| `glacial-wall` | Glacial Wall | Mage · Ice Prison (axe) | L | 1 (was 2) | Instead of a sphere, builds a 3-high ice wall facing you where the orb lands, 7 blocks wide. It lasts as long as the prison would. | 20 | 20 |
| `ball-lightning` | Ball Lightning | Mage · Lightning Orb (axe) | M | 1 | Where the orb would burst it hangs in the air for 2 s, zapping enemies within 3 blocks every 0.5 s for 25% of its damage, then bursts as normal (CLANS-303). | 3 | 3 |
| `permafrost` | Permafrost | Mage · Arctic Armour (passive) | E | 1 | The enemies you hit with Arctic Armour on get Slowness one level higher (CLANS-303). | 8 | 8 |
| `whiteout` | Whiteout | Mage · Blizzard (sword) | L | 1 | An enemy your snowballs keep catching for 2 s, with no break over 0.5 s, is frozen (stunned) for 1 s; the count then starts again (CLANS-303). | 8 | 8 |
| `cluster-bomb` | Cluster Bomb | Ranger · Explosive Arrow (bow) | L | 1 | The explosion throws out 4 bomblets that each explode 0.5 s later for 40% damage in half the radius. | 6 | 10 |
| `wildfire` | Wildfire | Ranger · Napalm Arrow (bow) | L | 1 (was 3) | The napalm field grows by 1 block a second, up to +4 blocks of radius. | 20 | 20 |
| `twin-gale` | Twin Gale | Ranger · Wind Dagger (sword) | M | 1 | Wind Dagger holds 2 charges, one coming back each cooldown (CLANS-301). | 3 | 3 |
| `fleetfoot` | Fleetfoot | Ranger · Agility (axe) | E | 1 | Agility gives Speed IV instead of Speed III (CLANS-301). | 8 | 8 |
| `tailwind` | Tailwind | Ranger · Wind Burst (axe) | L | 1 | Wind Burst holds 2 charges, one coming back each cooldown (CLANS-301). | 8 | 8 |
| `quickdraw` | Quickdraw | Ranger · Tri-Shot (bow) | L | 1 | Each trident hit takes 1 s off Tri-Shot's cooldown. Hits before the cooldown starts count once it does (CLANS-301). | 8 | 8 |
| `volley` | Volley | Ranger · Tri-Shot (bow) | M | 1 | Each of the volley's own tridents gives back one more trident on its first hit; given-back tridents give nothing back and start no cooldown (CLANS-301). | 3 | 3 |
| `double-tether` | Double Tether | Ranger · Roped Arrow (bow) | M | 1 | Roped Arrow fires at once on left click, fully drawn, with no bow draw, and holds 2 charges. Still one arrow: no Multishot (CLANS-301). | 3 | 3 |
| `crimson-tide` | Crimson Tide | Warlock · Blood Sphere (sword) | L | 1 | You steer the orb with your crosshair while you hold right click. Recalling it is instant. | 6 | 10 |
| `blood-pact` | Blood Pact | Warlock · Bloodshed (axe) | E | 1 (was 2) | The health you sacrifice is also dealt as damage, shared between enemies in the radius, at 75%. | 20 | 20 |

Drop weight totals: level 205, stat 410, generic 145, skill-specific 156 (116 of it Legendary). That makes 916 in
all, so any one build-defining Legendary skill-specific crystal is about 1 drop in 150.

## Reroll (CLANS-222)

Three Augment Crystals go in at the Imbuement Pedestal and one item comes out
(`AugmentRerollImbuementRecipe`, logic in `AugmentReroll`). Before it runs, the pedestal shows the rarity floor, the
odds of each rarity and that the result is an unidentified augment, and the player right-clicks again to confirm.

- **Upgrade.** Three copies of the same augment at the same tier make that augment one tier higher, as a known
  crystal. At the augment's top tier they reroll like any other three.
- **Reroll.** Any other three crystals give the unidentified augment ("Augment: ???",
  `champions:unidentified_augment_<rarity>`) of a rolled rarity. The pedestal does steps 1 and 2 below; the player
  right-clicks the item to identify it, which does step 3 (`UnidentifiedAugments.roll`). Any augment can come out,
  weapon or armour, including the ones put in.
  1. The *floor* is the lowest rarity of the three inputs. The result is never lower, and never Mythical.
  2. Starting at the floor, roll for each rarity step up and stop at the first failure. Each step succeeds with
     `base-step-chance` (8%) plus `bonus-per-input-above-floor` (4%) for every input above the floor, capped at
     `max-step-chance` (50%), so nothing guarantees an upgrade. Three Commons give about 92% Common, 7.4% Uncommon
     and 0.6% Rare.
  3. On identifying, pick an augment that has a tier of that rarity, by its **Reroll** weight above. It gets that
     tier. A rarity no enabled augment reaches is skipped in step 2. Identifying an unidentified augment from a
     drop uses the same pick, so both sources share one pool (obtainable augments with a positive reroll weight)
     and one set of odds. The pool is read when the item is identified, so a config change in between applies.

Settings live under `reroll` in `augments.yml`: `base-step-chance`, `bonus-per-input-above-floor`,
`max-step-chance`, `max-steps` (how many steps a reroll can climb, 4) and `upgrade-identical`.

Reroll weights are drop weights shifted toward overrides. Legendary single-tier augments weigh 10 instead of 6. This
makes the reroll the main, but still rare, way to chase a build-defining crystal without it flooding drops.

## Ids, config and keys

- **Augment id.** Kebab case, as in the tables. It is saved on the item, so it must never be renamed.
- **Config.** Champions `augments.yml`, one section per id with `enabled`, `base-rarity`, `tiers` (per-tier
  values) and `reroll-weight`, plus `floors` and `tier-weights`. A `drop-weight` left in a server's file is ignored.
  `/reload` reads it again (`SkillAugmentRegistry`); the augments themselves never change, so the live values are
  read through the socketed tier (`SkillAugmentTier.value`) or the registry (`AugmentState`).
- **Translations.** `champions.augment.<id>.name` and `champions.augment.<id>.description` (CLANS-223), in all 12
  shipped locales. Crystal lore also uses `champions.augment.target.*`, `champions.augment.value.<value name>` (one per value name in the catalogue) and `champions.augment.lore.*`. An
  augment that needs something other than a tag names its lore line with `requires(predicate, key)`.

## Where players see augments (CLANS-223)

- **Crystal name.** `Augment: <name>`, with the tier as a Roman numeral only when the augment has more than one
  tier, such as `Augment: Shadowstep` or `Augment: Swiftness I`. A socket shows the name and tier without `Augment:`.
- **Crystal lore.** What the tier does, the skills it affects (the named skill and its role, or the slot group plus
  required tags), then one line per tier with the values that change from tier to tier, this tier highlighted. The
  kinds of item it fits are listed under that, as for runes. The augment's kind isn't shown. The description is
  translated as several lines but wrapped per viewer as one paragraph (`ComponentWrapper.joinLines`).
- **Weapon and armour lore.** Each socketed augment once, with ×N and the stacked totals, then the empty sockets.
- **Build menu.** A skill in the viewer's active build shows its boosted level, values with the viewer's modifiers
  and the augments affecting it right now (held weapon for an active, worn armour for a passive). When a behaviour
  override rewrites it, the skill is marked overridden and the override's description replaces the skill's.
- **Staff.** `/augments <player> [augment]` gives crystals. `/augmentsockets add <augment> [tier] [count] |
  remove <augment> [tier] | clear` edits the held item's augments, checking only that the augment fits the item and
  that there are free sockets. `/attune sockets <n>` sets the socket count.

## Open questions for later subtasks

- Whether legendary weapons should take Augment Crystals. At launch they don't (see [Targeting](#targeting)).
- How Echo, Multishot and Chain affect skills that use cooldown charges. Settle this per skill as tags are assigned
  (CLANS-210 / CLANS-220).
