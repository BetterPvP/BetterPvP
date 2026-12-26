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

## Which plugin draws what

| Mob or object | Drawn by |
|---|---|
| Scenes, NPCs, props, cannons, supply crates, settlers, `SceneMob`s and weapon effects | Golem |
| Mobs that come from MythicMobs, with their health bars | ModelEngine |

Servers with MythicMobs run both plugins, and the others only Golem. Golem reads every model of its server, and ModelEngine
only those that MythicMobs' files name (see `docker/server/README.md`). An entity only ever wears the models of one of them.
`ModelEngineUsesTest` keeps ModelEngine out of the rest of Core.

## Hits

A Golem model has no entities of its own on the server. Its hitbox is the body's own size, and a hit on one of its bones
arrives as a normal hit on the body. Combat code needs nothing for it.

ModelEngine makes an extra entity for each hitbox. `ModelEngineDamageAdapter` cancels damage to those, and has searches
for nearby entities and thrown items find the MythicMobs mob they belong to.

## Traps

- Models load after the first worlds. World content that wears any needs `withRequiresModels(true)` on its binding,
  which also puts it up again after models are reloaded.
- `setHitboxSize` counts on top of `setSize`. Divide by the size for a hitbox that doesn't depend on it.
- Script keyframes for our code start with `betterpvp:` and arrive through `ModelScriptDispatcher`. Those of other
  plugins are left alone.
