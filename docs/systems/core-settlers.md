# Core: settlers

Status: Approved · Last verified: 2026-10-08, 5f976d8fd

## Purpose

`core/world/settler/` gives a site people who live there. A settler is data on its owner's record, and is
either a Worker, who builds, or a Resident, who lives there. Core rolls settlers, keeps rosters within their caps, staffs construction jobs with
crews and shows every settler as a mob in its site's world. Core knows nothing of what owns
a site. The module that owns a kind of site supplies its rosters, caps and numbers through one interface,
the way construction does (see `core-construction.md`). Camps are the one user today (see `clans-camps.md`).

## Main types

Root package, the model and the service:

| Type | What it is |
|---|---|
| `SettlerSite` | What a site's module supplies: roster, caps, permissions, look, home, way to work, click, crew and table hooks |
| `SettlerService` | The `SettlerSite` per site id, and every roster change: grant, remove, dismiss, assign, unassign |
| `SettlerResult` | Done with the settler, or refused with a red translated reason |
| `SettlerAction` | The player actions a site permits or refuses: Hire, Assign, Dismiss |
| `Roster` | Every settler one owner has at one site and the recent departures. Data only |
| `Settler` | One person: name, history line, rarity, kind, assignment, state |
| `SettlerKind` | Worker (joins construction crews) or Resident (wanders) |
| `SettlerState` | Idle or Working, by whether it has an assignment |
| `SettlerRarity` | Common, Uncommon, Rare, Legendary, each with its name colour |
| `SettlerDeparture` | A settler who left: name, rarity and when, kept for a week |
| `SettlerTable` | What new settlers are rolled from: name lists and history lines per source |
| `SettlerTemplate` | What a new settler must be: rarity, kind, source and history arguments |
| `SettlerGenerator` | Rolls a `Settler` from a template and a table |
| `SettlerLook` | Model, optional skin, idle, walk and work clips, size, and the tools it works with |
| `SettlerTool` | An item model for the hand and the clip played while working with it |

Events: `SettlerJoinedEvent`, `SettlerLeftEvent` and `SettlerAssignedEvent` (with the previous
assignment).

`crew/`, Workers on construction jobs:

- `CrewRule`: the `crew` job rule. It holds a job short of Workers until it starts and sets its rate to the crew's speed.
- `CrewService`: joins Workers to crews and lets crews go.
- `CrewNumbers`: a site's crew size, speed cap, extra speed and strength per rarity, and the crew speed they give.

`recruit/`, getting settlers:

- `SettlerCandidate`: a rolled settler who could join, its asking price and when it stops waiting.
- `SettlerOdds`: weighted rarity and kind odds. `pick` rolls any weighted map.
- `SettlerGrants`: how content outside the framework gives a site a settler, rolled from the site's own table.

`presence/`, settlers in the world:

- `SettlerPresence`: world content that gives every settler of a loaded site a body and keeps the bodies current.
- `SettlerNPC`: one settler's body, a mob of Golem (see `core-models.md`). It gives the body its moves.
- `SettlerBody`: one spawned mob and the clip its model plays, which the moves steer. Golem ends the moves of a mob only
  after that is gone, so each spawn has its own.
- `ToolHand`: the right hand of a settler with tools. It pulls one out of the pocket and puts it away again.
- `SettlerFactory`: the scene factory that spawns settler bodies as the mob `core:settler`. They are never spawned by command.
- `SettlerRelations`: makes settlers everyone's friends, so abilities against enemies pass them.
- `Attending`, `Gathering`, `Working`, `Wandering`: the moves, in the order in which they come first.
- `Trip`: a walk to one point, which searches for a way again when the body has none or is stuck. `Glance` faces a player
  close by.

## How it works

### Sites and rosters

A module registers its `SettlerSite` with `SettlerService.register(siteId, site)`. Settlers then live at every
instance of that site whose roster is loaded. Where the site id is unknown or the roster is not loaded, every action
is refused with `core.settler.not_loaded`, lookups are empty and both caps are 0. The roster is data, kept in
whatever record the module writes. The service calls `SettlerSite.changed` after every change, and a refused action
writes nothing.

### Joining and leaving

- `grant` adds a settler while the roster is below `populationCap`, and a Worker only while the roster's Workers are
  below `workerCap`. It joins Idle with no assignment and fires `SettlerJoinedEvent`. A settler already on the roster
  is refused. `refusal` answers whether there is room for a kind without adding anyone.
- `remove` takes a settler off at once for a reason and fires `SettlerLeftEvent`. It records a `SettlerDeparture` and
  drops departures older than a week. There is no leaving state.
- `dismiss` is `remove` for Dismissed, refused while `SettlerSite.jobRunning` says the settler is on a running job.

### Assignment

An assignment is the id of the structure whose crew a Worker is on (see Crews). Residents have none.

- `assign` makes a settler Working there and fires `SettlerAssignedEvent`. It refuses a Resident
  and a move off a running job. Assigning it where it already is does nothing.
- `unassign` makes a Working settler Idle. It is refused on a running job.
- None of these check a player's permission. Whoever calls them for a player does, as `CrewService.join` does.

### Crews

A job's crew is its `Job.staff`. A Worker is on a crew only while it is on the staff and assigned to that structure.

`CrewService.enlist` puts a Worker on a structure's job. It refuses, in order: not loaded, no job (none, or its time
is up), not found, not a Worker, already on this crew, busy (assigned anywhere else, even a paused job), the crew at
`CrewNumbers.maxSize`, and whatever `SettlerService.assign`
refuses. On success the site is written down and the job's rules are applied again
at once, so a crew that now has enough Workers starts the job. `join` is `enlist` for a player in a world, after the
site `allows` them Assign. A paused job or one waiting for its first crew can be joined.

`CrewRule.minimum` is how many Workers a job needs to start, the `workers` of its structure's build,
whatever the job is. An unknown type needs 0, and a job needing 0 runs with no crew at its listed time.

`holds` is true while the crew is smaller than the minimum, and it holds only the start (`holdsOnlyTheStart`). A job that
has run at all never waits for its crew again, so it always finishes on its timer. A settler no longer on the roster
does not count.

`CrewNumbers.speed` is the job's `rate`. The listed time is for the minimum crew of common Workers. All strength on the
crew beyond that minimum adds `extraSpeed` for each point, up to `maxSpeed`, so two extra common Workers at 0.5 run a job
at 2.0, and a rarer Worker in a minimum crew also speeds it up. The rate is at least 1, also with no crew left.

Leaving a crew:

- Unassigning a Worker takes it off the staff at once (on `SettlerAssignedEvent`). `SettlerService` refuses it
  while the job runs, through the site's `jobRunning`.
- A member that leaves the roster is dropped from the staff at the next sweep.
- When a job's time is up, its crew is let go once, before anyone claims the structure. The staff is
  cleared and each Worker is unassigned and Idle.
- A cancelled job or a removed structure lets its crew go too.

`CrewService` releases on `StructureStatusChangeEvent`, `StructureRemovedEvent` and a 5 second sweep of every loaded
worksite. The sweep catches jobs that finished while their world was closed, and unassigns anyone whose assignment
points at no job, a finished job or a job whose staff lacks it.

### Rolling

`SettlerGenerator.roll` gives a new id, the template's rarity and kind, a name of a first name and a byname, and
a history line picked from the source's lines.

Strength is never stored on the settler. Readers take it from the site's numbers by rarity, so a change reaches
settlers who exist.

A record written when settlers had professions still loads. A saved `profession` of `builder` reads as a Worker and
anything else as a Resident, and the kind is written in its place.

### Recruiting

`SettlerGrants.grant` rolls a settler from the caller's template with the site's `table` and adds it through
`grant`, refused when the site has no table or no room. `SettlerOdds` and `SettlerCandidate` are building blocks for a
site's own recruiting. With no weight above 0 it rolls a common Resident.

### Presence

The module binds `SettlerPresence.content()` to its site's worlds. On install, and every 5 seconds after, it spawns a
`SettlerNPC` for each settler on the roster and removes bodies of settlers who left. Joins and departures act at once.

- A body is anchored at `SettlerSite.home`, or the world's spawn when the site gives none. It is chunk-managed and is
  dressed again each time it spawns: the look's clips, the model at its size with a 1.5 hitbox, the skin when it is
  installed, a nameplate of name and kind on the head bone, and an end rod particle for a Legendary.
- A missing model, skin or clip is logged once. Without its model a body shows none, and without a clip it stands
  still for that state. A look can name a clip of another model as `model:clip`, which moves the bones both rigs have.
- Its moves are one list, and the first that fits is what it does: attending a player for 4 seconds, gathering at a spot,
  working (speed 0.8 along `SettlerSite.wayToWork` while Working with an assignment) and wandering (speed 0.6, 2 to 12
  blocks around home, rests of 5 to 15 seconds, only to places where it can stand). At its post it faces its work. While
  it rests it faces the nearest player within 5 blocks.
- A walk that is stuck for 5 seconds searches for a way again. After 20 searches the settler is lost, and rests before it
  tries again.
- All moves need the state `WATCHED`, which the body has while a player is within 32 blocks. The server stops ticking
  animals further out, so it stands still before that. It looks for players once a second.
- A look with tools works with one of them. At its post the settler pulls one out, which grows to full size in its hand,
  and plays that tool's clip in place of the look's work clip. Whatever ends the work, such as a player talking to it,
  puts the tool away. With several tools it switches every 20 to 40 seconds.
- The tools' clips and the bone that holds them are in `constructor_tools.bbmodel`, which has no cubes. Core ships it and
  copies it to Golem's models each time it enables, before Golem reads them. When Golem lacks it, settlers play the look's work clip.
- The look's clips play through `SettlerBody`, and the model's own ones for standing and walking are off.
- Bodies are for show. Jobs run on the roster and the clock, and never read where a body is.
- An assignment change replans a spawned body. A right-click attends the player, then calls
  `SettlerSite.interact`.
- `gather` sends every spawned body of a site in a world to a random point 1 to 3 blocks from a spot, where it rests once.

## Extending it

A new kind of site:

1. Implement `SettlerSite`. Return the loaded `Roster`, write it down in `changed`, and supply `populationCap`,
   `workerCap`, `allows` and `look`.
2. Override `home`, `wayToWork` and `interact` for the world and `table` for rolling.
3. Register it with `SettlerService.register` under the site id.
4. Bind `SettlerPresence.content()` to the site's worlds.

A construction site with crews:

1. Give each `StructureBuild` its `workers`.
2. In the `SettlerSite`, return the site's `CrewNumbers` from `crewNumbers`. Report `jobRunning` for a Worker on its crew
   while the job runs and is not held.
3. Return the `CrewRule` from the `ConstructionSite`'s `jobRules`.

Give a site a settler from content with `SettlerGrants.grant`.

A tool for settlers, in `settlers.yml`:

1. Give the resource pack an item model that sits in the hand by its `thirdperson_righthand` display.
2. Add a repeating clip to `constructor_tools.bbmodel` that moves `ir_tool`, the arms and the body, and
   keeps `ir_tool` at scale 1, since the tool is hidden in the pocket without that. A new tool grows during its
   first 1.1 seconds, so start with a calm moment and no sounds.
3. List both under the look's `tools`.

## Gotchas

- Departures older than a week are dropped only when someone else leaves.
- A crew is let go when the time is up, not when the structure is claimed. A job Ready to claim has no crew.
- Moving a Worker between crews is two steps: take it off, then join. Joining refuses a busy Worker.
- A settler's body is invulnerable and its model never flashes hurt, so settlers cannot be harmed.
- Settlers need Golem's mobs module. On a server role without it their bodies don't spawn.
- Presence never moves a body whose chunk is not loaded. It asks for the post again when the body spawns.
