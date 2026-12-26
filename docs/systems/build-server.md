# The build server

Builders work on a server of its own, apart from the ones players are on. It runs `plugins/buildserver` and none of the
other BetterPvP plugins, so it holds no player data and has no game rules. `plugins/buildserver` needs
FastAsyncWorldEdit, Golem and Mapper, and carries Dagger, Jackson, `libs/structure-format`, `libs/datapoint-types` and `libs/placed-models` in its own jar, since
Core is not there to load them.

## Who gets in

The proxies only let someone through who has `betterpvp.build.join`, or who an administrator sent. The server reads
the same permission through Bukkit, so whichever permission plugin runs there answers it. `Builders` is the one place
that asks.

- A builder arrives in creative.
- Anyone else was sent to look around, and arrives as a spectator. Operators count as visitors too.

`LastPlaces` remembers where everyone was last. While a player connects, `Arrivals` loads that build, so they arrive in the
same spot. Someone new starts in `lobby`, an empty world with a small platform that `Lobby` makes at every start, and
everyone respawns there. A build that takes longer than 10 seconds to load is waited for in the lobby.

The proxies answer `/server build` and `/leave`, and add them to autocomplete: `/server build` for builders on every other
server, and `/leave` on the build server. The rest of `/server` is part of Core, so on the build server it only points to
`/leave`.

## The mod

[`mods/build-mod`](../../mods/build-mod/README.md) adds buttons to the escape menu of builders, below Disconnect. It says `Hello` on
every server it joins, as a plugin message on `betterpvp:build`. `BuildModListener` on the proxies answers with the Build
server button, and on the build server it lets the message through to `ModMessages`, which answers with the buttons
there. A `Press` names the action of the button. The proxies answer Build server and Leave, since both move the player.

Someone without `betterpvp.build.join` gets no answer, and every `Press` checks it again. The messages are JSON, and
both sides skip types and fields they don't know. `Hello` carries the mod's protocol number. When it is below
`Hello.OLDEST`, the proxies answer with an Update the mod button that opens the download, whichever server the player is on.

`Buttons` carries the server's side of both numbers. The mod is off on a server that it doesn't work with, in either direction:
it ignores everything but `Buttons`, and a warning says why. `ModUpdates` looks at the `build-mod` release when one of our servers
answers, at most every ten minutes. The `Build mod` workflow signs the file there with the secret `BUILD_MOD_SIGNING_KEY`, and the mod has
the public half of that key. It says the number of the newest jar, its protocol, what it depends on and its checksum. A newer jar that the server
can follow gets a warning. One that this Minecraft, Fabric or Fabric API can't start isn't downloaded. Update mod in the escape menu downloads it, or Auto beside it does so by itself. The new jar goes beside the
old one, since Windows keeps that locked, and Fabric starts the newest of the two. The mod deletes the old one on the next start.

The Builds button is a `Press` that `ModMessages` answers with `OpenScreen`. The screen asks for the builds with
`FindBuilds`, which holds the search, and gets 50 at a time in a `BuildPage`. The search finds names and
the people who are in a build. What is live comes first, and then what a builder was in last. `BuildGrid` has a cell for every match
at once and asks for another page when one of its cells scrolls into view. Picking one sends `EnterBuild`, which does the same as
`/builds open`. New build sends `CreateBuild` with the name and the build to copy, if any. Buttons get their text from the
server, and the screens have their own language files.

A cell shows a picture of the build, or a block without one. `BuildCamera` takes it when a builder opens the escape menu or the chat
in a build, at most every 5 seconds and not in the first 10 after coming in, since every way out goes through one of them and afterwards it is too late. The menus and the
mod's own boxes aren't in it. The mod makes a JPEG of at most 23 KB of it, which fits in one message (`BuildPicture`). The server keeps the
newest one of each build in `BuildRecords`, with when it was last opened. `LastPlaces` saves those in the store in the same folder as
where builders were last, so they need no snapshots of their own. The mod asks for a picture with `FindPicture` once its cell shows
(`BuildAlbum`).

## Uploads

The Uploads button opens a screen that takes worlds and schematics dropped on the game or picked in the computer's own file
window, and lists everything that was uploaded. A schematic is a `.schem` or `.schematic` file, and loading one puts it on the player's WorldEdit clipboard. A
world is a zip or its folder, which the mod zips with only the files the server uses.

A file travels over the game's own connection, so there is no address to upload to and nobody uploads who isn't on the build
server with `betterpvp.build.join`. The mod offers it with `StartUpload`, and once `UploadReceiver` accepts it sends the
bytes on `betterpvp:upload`, a second plugin message channel without JSON. `UploadStatus` tells the mod how far the server
is, and the mod never gets more than a megabyte ahead of it. It also stays at 3 MB a second, since Velocity ends a connection
that sends more than 5.

`UploadLibrary` checks each file on a thread of its own, one at a time. `SchematicFile` goes by what is in the file and not
by its name. It reads all of it with a limit on the unpacked size and on the number of tags, and refuses a file that is
broken, that isn't a schematic or that comes from a newer Minecraft version. Command blocks become air, and `CommandCleaner`
drops command blocks in chests, command block minecarts and every click that could run a command. The mod shows the reason
for a refusal, in the player's language.

`WorldFile` does the same for a zip. It looks for the folder with `level.dat` and uses the overworld's `region` and
`entities` files and the spawn. Everything else is left out, such as datapacks and players. It refuses a zip with paths that
lead outside it, never unpacks a file under the name it has there, and stops at a gigabyte. `RegionFile` reads every chunk,
cleans it and writes the region again. It doesn't read chunks packed with LZ4, which only servers set to it write.

`Visits` takes a builder to an uploaded world, as a spectator. The world is a copy that comes from the store for the first
visitor and goes when the last one leaves, so the upload never changes. The mod shows the world's name on top meanwhile, as
told by `Visit`.

"Edit here" makes a build of the world that the builder visits. Its button in the escape menu works only there. The mod asks
for a name and sends the usual `CreateBuild` with the id of the upload, and the builder goes on at the same spot in the new
build. The upload stays as it was.

A lead builder can delete an upload at the end of its row, for everyone, but not while someone visits it.

Uploads are in the same store as the builds. The entry of an upload holds its kind, time, size and name, so the list needs
nothing else. A file can be 500 MB, and there can be 100 uploads. They are saved beside the other calls to the store, so a
large one doesn't hold up a build. A server that stops first saves the files that have arrived.

## Builds

Each build is a world. `Builds` fetches it when someone opens it, and everyone who opens it is in the same world.
`/builds open <name>` and `/builds new <name>` do this without the mod. A name can have any characters. World keys and the
store can't, so `BuildNames` writes the others as a dot and a code: `New spawn` is the world `build:.004eew.0020spawn`.

A copy starts from the newest version in the store. A build that is open is saved first, so nothing is missing. The copy
gets a world id of its own, since Paper refuses two worlds with the same one.

`BuildStore` keeps the builds, since the server's own disk starts empty every time. `ResticStore` has restic do it, with
one snapshot for each save and a tag that names the build. Each time the last person leaves the server, it drops old
versions: every save of the last 2 days stays, then the last one of each day for 30 days, then the last one of each
month. A save, a load or the server stopping cuts that short, and the next time does the rest. restic reads the
repository and its logins from `RESTIC_REPOSITORY`, `RESTIC_PASSWORD` and the `AWS_*` variables.

`Autosave` saves the builds that have people in them each `save-minutes`, 5 by default. It also saves a build when the last
person leaves it, and all of them when the server stops. `OpenBuild` first writes the world out and copies what changed to
`plugins/BuildServer/builds/<name>` on the main thread, so that restic never reads a file while the server writes it.
Files that only hold a running clock don't count as a change. `SavedFolder` skips a build with no changes, and tries a
save that failed again with the next one. A server that stops waits at most 150 seconds for the store, since the cluster
ends it after 180.

## What is live

Game servers load their worlds from the asset store, a restic repository of its own that the `assets` tool also writes.
Every server takes the newest version of a world when it starts, unless its image pins the versions (see
[docker/server/README.md](../../docker/server/README.md)). `ResticAssetStore` reads it with the `ASSETS_*` variables
that every server has.

`plugins/clans/src/main/resources/places.json` names the places a build can go live as, and the world each one is in
the store. It lies with the plugin the places belong to, and Gradle copies it into this plugin's jar. `LivePlaces` matches
it with the newest versions. A version that came from a build has a `build=` tag with its name, and the list shows that
build as live. A version without the tag is in the list under the name of its place.

Opening one of those makes a build of it, with its blocks, entities, spawn and the files of plugins such as the datapoints.
`GameWorld` leaves the rules of the live world out, such as `level.dat`. When the asset store can't be read, builds still
work and the list only misses what is live. It is read again when it is older than a minute.

## Structures

The structures of a set are built in one world, such as all buildings and upgrades of the camp in "Camp structures".
`plugins/clans/src/main/resources/structure-sets.json` names the sets and the folders their structures are in. The world of a
set is a build with the name of the set. It is always in the list, and saved and shared like any other.

`StructureWorlds` makes that world of flat grass. When someone opens it while nobody is in it, it takes the structures from
the asset store that have no plot yet, and gives each one a plot with its blocks and datapoints. The stages of a building stand in a row, and
the upgrades share one. The block of the anchor stands on the ground, so what is below the anchor is in the ground, like it is in a
camp. When another version of a structure was
published from somewhere else, it replaces the one on the plot. A plot with unpublished changes stays, and its next publish goes
over that version.

`Plots` is the list of plots with the box of each, in `plots.json` in the folder of the world. It also holds a hash of
what each plot held when it was last published.

The Structures button is there instead of Edit here in the world of a set. `StructureList` sends the mod every structure at
once, looks at all plots, and sends the list again with the state of each. `PlotReader` copies the chunks of a plot on the
main thread and does the rest beside it. A structure is changed when the hash of its plot differs from the published one,
and can't be published without a `structure_anchor` datapoint that has a direction. A datapoint that is only partly in the
box is left out.

Everyone in the world gets the list when they enter and when a plot changes. `PlotView` in the mod shows the name of each
structure over its plot, and the box of the plot the player is at. A click in `StructuresScreen` takes the player to a plot.
`PlotEditor` makes new plots and moves the sides of one, for any builder. A new plot is 16 blocks on every side and stands at the end of
its row. A building without a number in its name gets stage 1. A side is at most 128 blocks long, and stays a block away from
other plots.

`StructurePublisher` publishes the structures that are new or changed, for lead builders. The stages of a building are one
asset, so its new version starts as a copy of the newest one and only gets the files that changed. Assets without a
change get no new version.

## Datapoint types

A type says what a datapoint is for: the shapes it can have, its name, group and icon, and its properties, such as the name
and skin of an NPC. Each feature defines the types it reads in a class beside it, such as `ShipDatapoints` beside `ShipService`,
and each plugin lists its own in one class, such as `ClansDatapoints`. The classes are in `libs/datapoint-types`.

Building the plugins runs those lists (`writeDatapointTypes` in the build server's `build.gradle.kts`) and puts all types in
the build server's jar as `datapoint-types.json`, so the build server knows them without the plugins. The task runs without
a server, so a type can only use constants. A new plugin with types has to be added to that task.

A datapoint is saved the way Mapper saves it, as a name with tags. The type isn't saved. `DatapointType.matches` finds it from
the shape and the name:

- Most types have one name, such as `npc_resident`.
- With a `regionProperty`, the name holds the value of that property, such as `shops:blacksmith` for the shop.
- With a `mark`, the type is known by a tag and can have any name, such as a map icon by `icon`.

The game's own checks of saved datapoints don't change, and it ignores tags it doesn't know. `MapperTags` offers the
properties as tags in Mapper's editor, on the build server and on the game servers.

Quest NPCs are named in the panel and have no type.

### Changing them with the mod

A builder's mod gets every type when it starts (`DatapointTypeList`) and the datapoints of the build when they enter
it (`Datapoints`). They come again when someone saves with Mapper. `PutDatapoint` places or changes one and
`RemoveDatapoint` deletes one. `DatapointAnswer` says what is wrong with it, or that it is saved, and everyone in the
build gets the change.

`DatapointEditor` reads and writes `dataPoints.json` for each change, so what someone saves with Mapper counts as well, and
two people who change different datapoints lose nothing. The last one to change the same datapoint wins, and one that was
deleted meanwhile doesn't come back. The other datapoints are written as they were read. Each
stop of a path has a direction of its own, which a resident turns to while they pause there. The mod gets it and sends it back.
A point keeps the one that was saved, since the mod doesn't get that. A change also goes into the list of anyone who is editing that world with Mapper, since Mapper saves that list as a whole.

The mod's `DatapointView` draws every datapoint near the player as its shape, with a color for each shape, another for placed
models and gray for one without a type. None of them is green, since most ground is. `WorldMarks` gives lines a dark edge and
names a dark backdrop, so they stand out on bright ground as well. The names over structure plots look the same. A type with
`person` shows a still figure instead, which is only drawn and never in the world. Hiding the interface (F1) hides them too.

`DatapointTools` is the bar that B puts in the place of the hotbar. It takes the clicks, the number keys and the scroll wheel
before the game sees them, so the inventory never changes. The bar has a slot for each of the five shapes, and a sixth for
models (see [Placed models](#placed-models)). The number key of a shape opens `TypeScreen`, with every type that shape can have,
and the picked one stays in the hand until a right click empties it. A left click places a
corner or a point, and Enter finishes a polygon or a path. The form only opens when the type needs something filled in. A right
click takes back the last corner, empties the hand, or opens the smallest datapoint that is aimed at, in that order.

What the next click places shows where the mouse is. A perspective faces the builder at first, and the scroll wheel turns it. A type
with `viewpoint`, such as a camera, goes where the builder stands and looks the way they do, and so does one without a type.
A stop of a path goes where the mouse is and faces the way the builder looks, which an arrow shows at every stop.
Moving a path draws all of it again, so each stop takes the new direction, also one that is clicked where it was.

`DatapointScreen` builds its fields from the properties of the type, `DatapointPicks` has the
lists it opens, and `DatapointDraft` holds what is filled in, with the properties that no type knows.

A middle click takes a copy of a datapoint in the hand, with its type and properties. An id has to stay the only one, so it isn't
copied.

`DatapointsScreen` (C) has every datapoint on a map from above, `DatapointMap`, with the types and how many there are beside it. What
the build still needs is on top of those. A type that is clicked shows alone, and the mouse on one fades the rest. On the map the
scroll wheel zooms at the mouse and dragging moves it. A click on a datapoint goes there (`GoTo`) and a right click opens it, from
anywhere. When several are under the mouse, a click lists them beside the map instead. An area counts at its edge, so that what is
inside it can be clicked. The ground comes from the chunks that the client has or had since it entered the world (`MapGround`).
Elsewhere it is dark, with the datapoints on it all the same.

`Movement` on the server decides about everything that moves a builder: noclip (N, `Noclip`), standing in the middle of a block
(Z on the floor, X halfway up, `Center`) and `GoTo`. None of it works outside a build. With noclip on it allows the moves that
Paper would undo, and the mod only turns it on when the server says so. `PlayerMixin` then gives the player the game's own
way of moving through blocks, and `NoclipMode` keeps them flying. Noclip ends when they leave the build.

`DatapointChecks` is what a changed mod can't get around: the shape, required properties, how values are written, an id that
is used once, and whether the datapoint, item, particle or map icon that a value names exists. It doesn't look at a value
that was already saved that way, so an old datapoint can still be moved. `PropertyValues` knows Minecraft's own names and
answers the mod's search for them (`FindChoices`). `AssetNames` adds the structures and models that are in the asset store,
the way a datapoint writes them: `camps/great_hall_1` for a structure and the name of its file for a model. It
reads them when someone enters a build and after structures are published, and not for each change, because every read
downloads from S3. As long as the asset store can't be read, any name is fine.

`Datapoints` also says which types the build can't do without, from `places.json`, for what it is live as. `Publisher`
refuses a build with a datapoint that lacks a required property.

### The structures they place

Some datapoints place a structure in the game: a ship at its berth, a building where a new camp starts and an upgrade at its
spot. The mod draws that structure where it will stand, also while the datapoint is moved. J hides and shows them, for that
builder alone. Nothing of it is a block in the world, so it can't be broken, walked on or saved.

A property says which structure its value stands for with `withStructure`, where `*` is the value: `camps/*_1` for the first
stage of a building. The structure turns with the datapoint in quarter turns, the way the game places it. A type with
`unturned` keeps the direction it was saved in, such as an upgrade, which turns with the building it belongs to.

The mod asks for a structure until it has it (`FindStructureBlocks`) and gets its blocks compressed (`StructureBlocks`).
`StructurePreviews` reads them from the asset store and keeps them, so each version is downloaded once while the server runs.
The mod works out the visible sides once (`StructureMesh`) and draws them at full brightness. Water, and the models and datapoints
inside a structure, aren't shown.

## Placed models

A model that is only there to look at is part of the build, like a block. `PlacedModel` in `libs/placed-models` keeps it in the
world as a marker, an entity of Minecraft that is never sent to players and has no AI, gravity, collision or health. The
marker's own data holds the model's name, skin, size, colours, animation and its speed, and the marker's position and yaw are those of the
model. So models are saved, published, copied for each camp and restored with the chunks they stand in, and
FastAsyncWorldEdit copies, turns and undoes them when it takes entities along. It only does that with the flag `-e`, which
`WorldEditEntities` adds to its commands on the build server.

Nothing in a marker says how a model is drawn. `ModelDrawer` in `libs/placed-models` watches markers come and go and shows each
one with Golem. It logs a model that the server doesn't have once and leaves it out. The build server plugin runs it there, and
Core on game servers (`PlacedModelsFeature`). The mod never talks to Golem, only to the build server, which checks every message.

`PlacedModels` lets the mod change them with the messages for datapoints, as a type with the id `model`. Only markers in loaded
chunks are known, and every builder in the world hears of one when it comes or goes, whatever caused that. A changed model is a
new marker, so whoever draws it needs no other sign. `DatapointChecks` and the limits on size, speed and colour apply as they do to
datapoints.

The sixth slot of the mod's bar is `ModelTool`. Its key opens the list of models, and the one that is picked stays in the
builder's hand: the scroll wheel turns it in steps of 15 degrees, Shift or Control with the wheel changes its size, a left
click places one on the surface that is aimed at, and a right click puts it away. The key that swaps hands (F) opens
the properties of the one in the hand, and the next ones keep them. With an empty hand, Shift or Control with the wheel changes
the size of the model that is aimed at, sent at most once a tick, a left click removes the
model that is aimed at, a right click opens its form and a middle click takes a copy. The mod only marks models while this
slot is chosen. Those in the world are drawn by Golem.

The mod tells the server what is in the hand and where it is aimed (`AimModel`), at most once a tick. The server keeps that as
a marker in the player's metadata that is never added to the world (`PlacedModel#aim`), so it can't be saved or copied.
`AimedModels` shows it to that player alone, with a white outline.

The list is `ModelScreen`, a panel beside the world. The model that is chosen stands in the free part of the window, where dragging
turns it and scrolling changes the size it is taken in, and its animations are listed under the models. The mod works out where that is and how much room there is,
closer by when there are blocks in the way, and sends it with the same message (`AimModel#room`). `AimedModels` measures the
model and gives it the size that fits. The mod asks for every model when the list opens, so a search needs no answer from the
server unless there are more than `PropertyValues` sends at once.

"See all" opens `ModelsScreen`, every model in a grid on the whole screen. Each one plays its idle animation, or stands still
without one, and a checkbox pauses them all. The one that is picked shows beside the grid with its animation, speed, size and
colour, and the grid gets narrower for it. Models that show nothing until an animation plays are effects, and have a list of
their own.

The menu draws these models itself. The looks of their bones are in the players' resource pack, in Golem's item models. Where the
bones are comes from the build server, which asks Golem ten times for every second of an animation (`ModelPreviews`) and sends it
compressed (`ModelMotion`). The mod asks only for what shows (`FindModelMotion`), 16 at once, keeps the answers until the menu
opens again (`ModelMotions`), and fills in what is between two moments (`ModelFigure`). The idle animations of 300 models are
about 500 KB together. The mod has none of Golem's code.

H hides every model from the builder who presses it, those of props included, and shows them again (`HideModels`). Others keep
seeing them. `ModelDrawer#setHidden` hides the ones that come later too, until the builder leaves the server. The model in
the hand keeps showing, and so do the boxes of datapoints.

The build server asks Golem for the animations of a model when the mod wants them (`FindAnimations`). A property of the kind
`ANIMATION` offers those of the model in the same datapoint. The server saves any other name as well, since a build can be older
than its models.

The build server has every model in the asset store. The game servers have those that `docker/server/models.json` lists.

### Props

A `prop` is a datapoint that the game puts up with code, because it can have a label, clicks, sounds, particles and motion.
`PropModels` shows the model of every prop in a build. Its markers are never added to the world, and `PlacedModel#show` keeps
them in the world's metadata, where `ModelDrawer` looks four times a second. So they can't be saved, published or copied.

A prop with nothing but a model, skin, size, colour and resting pose can become a placed model
(`Datapoint#canBecomeModel`). Its form has a button for that, and the list of datapoints (C) has one for all of them, which
takes a second click (`TurnIntoModels`). `DatapointEditor` removes the datapoint and places the model where it was. A resting
pose becomes the animation. Without one a model plays its animation `idle` if it has that, in both. What the scripts in an
animation do, such as sounds at a hammer blow, only a prop has. There is no way back but an older version of the build.

### In structures

A structure file holds the models on the plot as datapoints with the name `placed_model` (`PlacedModel#toTags`), so they turn
with the structure like any datapoint. One right on an outer face of the plot belongs to it too. They count as a change of the
plot, and stand on it as markers again when a published structure gets a plot. On the game servers `StructureModels` puts them
up with whatever shows the structure, as scene objects that are never saved with the world.

## Publishing

The Publish button publishes the build the player is in, after a screen that says what it replaces. It is there for players with `betterpvp.build.publish`, when the
server has a login that can write to the asset store in `ASSETS_PUBLISH_AWS_ACCESS_KEY_ID` and
`ASSETS_PUBLISH_AWS_SECRET_ACCESS_KEY`. `Publisher` checks the permission again for every request.

`PublishOptions` tells the mod which places there are, what is live in each, and which of the datapoints a place needs are
placed in this build. Those needs come from `places.json`, and what is placed from the `dataPoints.json` Mapper saved. The
mod greys out its button while one is missing, and the server refuses such a build too.

`PublishChecks` looks at every datapoint of the build, and refuses it at the first one that can't work in the game. The message
names its type, where it is and what is wrong: a required property is empty, a value isn't valid, it names a route, berth or NPC
that isn't in the build, another one of its type has the same id, or it has the name of a type and a shape that the type can't
have. A datapoint with a name that no type has is never wrong. A structure is checked with the datapoints on its own plot.
One with a problem is left out when the others are published, as is one with two anchors, boarding points or helms, and the message says why.
A ship without a boarding point or a helm is published with a warning. A structure counts as a ship when it has one of
the two, or an anchor with a capacity.

The same goes for a model that is placed in the build and that players wouldn't see. `UsedModels` finds the names of all placed
models in the saved world and of those that props and residents have, and `ModelSources` says which of them no group of models in the asset store has, or the resource
pack lacks. `PackModels` reads the pack's own list of models from the pack server that `pack-manifest` in the config names.
When that server doesn't answer, only the asset store is checked. A structure with such a model has the state `no-model`, and is
left out when the others are published.

What is published has a list of the groups of models it needs: `placed-models.json` in the folder of a world, and
`<structure>.placed-models.json` beside the file of a structure. The scripts of the server image load those groups on top of the
ones a role always loads, see [docker/server/README.md](../../docker/server/README.md).

Going live adds a version of the place's world to the asset store, with who published it as the author and the build in the
`build=` tag. Older versions stay. The rules of the live world stay too, such as its game rules and difficulty, and
`GameWorld.replace` moves its spawn to the one of the build. Without a place, the build is published as
`builds/build-<name>`, a world no server loads by itself.

Two files change on the way. `MapperFiles` takes the game mode out of Mapper's `metadata.json` when it is Build, since game
servers ignore the datapoints of such a world. The camp's own map, `data/bpvp_map.dat`, stays as it was in the world the
build was made from, so after big changes `/map reset` in the new world has to draw it again.

What was live before stays in the list as a build. When it didn't come from one, it becomes one first, with a number
after the name of its place when a build already has that name. Publishing it again brings it back. Game servers load
what is live when they start, and publishing restarts none. Every cluster that reads the same bucket gets it.

## Starting and stopping

`ServerLifecycle` tells the Agones sidecar that the server is ready once Paper has loaded, which lets Placement hand it
out. The server image sends the health pings.

`IdleStop` stops the server when no builder has been on for `idle-minutes`, 10 by default, in
`plugins/BuildServer/config.yml`. Visitors don't keep it on. The time also runs from the start, so a server that nobody
reaches stops again.

However the server stops, the plugin first kicks everyone with `ServerKicks.CLOSING`, which has the proxy move them on
instead of disconnecting them. Then it saves every build, and only then tells Agones that the server is done, since
Agones may end it right away.
