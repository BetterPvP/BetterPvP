# Models

Core shows models with Golem, our own model plugin. Its API types, such as `ShownModel` and `Wearer`, are used as they
are. `core/models/Models` is the one class that finds Golem, since Golem starts after Core. Plugins get it through
`CoreServices`.

## Showing one

| Call | What it does |
|---|---|
| `models.place(model, location)` | Stands a model at a place until it's removed. It plays nothing by itself |
| `models.wear(entity, model)` | Puts a model on an entity and hides the entity. The model goes when the entity does |
| `models.wear(entity, model, skin)` | The same, with the bones of another model where both have one of that name |

A model that isn't loaded is an error that names it. `models.exists` asks first.

A scene object implements `HasModels` and calls `wear` from `onInit` or a decorator, because both run again each time its
body spawns. `Clips` turns the names in configs and on markers into something to play, where `model:clip` is a clip of
another model. `ModelTint` reads and applies colours.

## Mobs

`core/mob/Mobs` spawns and finds the mobs of Golem by name. A plugin hands the ones that it makes in code to
`mobs.register` from a feature, as `MobType`s. All others come from Golem's mob files, where `rat.json` is the mob `rat`.
Golem reads the files when it starts and when it reloads, and has them in memory in between, so a spawn reads no file.
When a plugin and a file have the same name, the plugin's mob spawns and the log says so once. A name that neither has
logs one line and spawns nothing.

Golem's mobs module, `modules.anima` in its config, is only on for the server roles that run dungeons, events and camps.
Settlers are mobs of Golem too (see `core-settlers.md`). A mob that was saved with its world is removed when it loads
after a restart.

| Call | What it does |
|---|---|
| `mobs.spawn(name, location, level)` | Spawns one. With a loot table behind it, it also drops what that gives. The level is Golem's `Mob.LEVEL`, so a mob file can say what each level gives. Less than 1 is 1 |
| `mobs.find(entity)` | The mob that an entity is, if any |
| `mobs.is(entity, name)`, `mobs.all()` | Asks for one kind, or for all in loaded chunks |

Hits by and on these mobs go through Core's `DamageEvent`. `MobCombat` applies what a hit of a mob has of its own.
Of a hit with settings of its own, such as one of a mob from a file, those are `piercing`, `quick` and `knockback`. Its
poison becomes Core's, by `MobPoison`, since only that hurts and shows in the health bar.
`Hits` holds what can be said about all hits of a mob: they leave no immunity, don't knock back, or spare players who block.
How much of a hit on a mob counts is what Golem says, from the parts `takes` and `blocks` of its file. `MobCombat` puts
that on the event as `share`, which comes after all modifiers, so the damage indicator shows what really counted. A hit of
which nothing counts never becomes a `DamageEvent`, so it does no damage and no number shows. What a skill does besides
its damage, such as slowing, still happens unless the skill looks at whether its hit counted. Golem leaves the game's own
damage event alone.
A hit doesn't reach a player whom the mob can't see, unless it is an arrow or a shot of Golem, or a state of `Hits` says that it does.
A hit with `walls` in its file is left to Golem, which looks for walls from the place of the hit and not from the eyes of the mob.
`MobArrows` shoots an arrow that points where it flies and is aimed for the distance.
Knockback resistance is the game's attribute.

## Hits on models

A Golem model has no entities of its own on the server. Its hitbox is the body's own size, and a hit on one of its bones
arrives as a normal hit on the body. Combat code needs nothing for it.

## Traps

- Models load after the first worlds. World content that wears any needs `withRequiresModels(true)` on its binding,
  which also puts it up again after models are reloaded.
- `setHitboxSize` counts on top of `setSize`. Divide by the size for a hitbox that doesn't depend on it.
- Script keyframes for our code start with `betterpvp:` and arrive through `ModelScriptDispatcher`. Those of other
  plugins are left alone.
