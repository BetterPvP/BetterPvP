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
| `SettlerLook` | Model, optional skin, idle, walk and work clips, and size |

Events: `SettlerJoinedEvent`, `SettlerLeftEvent` and `SettlerAssignedEvent` (with the previous
assignment).

`crew/`, Workers on construction jobs:

- `CrewRule`: the `crew` job rule. It holds a job short of Workers until it starts and sets its rate to the crew's speed.
- `CrewService`: joins Workers to crews and lets crews go.
- `CrewNumbers`: a site's crew size, speed cap, extra speed and strength per rarity, and the crew speed they give.
- `CrewTally`: who did how much of one job, sampled while it runs. `CrewTally.Share` is one Worker's part.
- `CrewTallies`: a `CrewTally` for each running job on a loaded site, and the last finished one per structure.

`recruit/`, getting settlers:

- `SettlerCandidate`: a rolled settler who could join, its asking price and when it stops waiting.
- `SettlerOdds`: weighted rarity and kind odds. `pick` rolls any weighted map.
- `SettlerGrants`: how content outside the framework gives a site a settler, rolled from the site's own table.

`presence/`, settlers in the world:

- `SettlerPresence`: world content that gives every settler of a loaded site a body and keeps the bodies current.
- `SettlerNPC`: one settler's body, a `SceneMob` (see `core-mob-ai.md`).
- `SettlerFactory`: the scene factory that owns settler bodies. They are never spawned by command.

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
- The `unassign` and `dismiss` that take a `Player` check `SettlerSite.allows` first and refuse with
  `core.settler.not_allowed`. `grant`, `remove` and the forms without a player check no permission.

### Crews

A job's crew is its `Job.staff`. A Worker is on a crew only while it is on the staff and assigned to that structure.

`CrewService.enlist` puts a Worker on a structure's job. It refuses, in order: not loaded, no job (none, or its time
is up), not found, not a Worker, already on this crew, busy (assigned anywhere else, even a paused job), the crew at
`CrewNumbers.maxSize`, and whatever `SettlerService.assign`
refuses. On success the site is written down and the job's rules are applied again
at once, so a crew that now has enough Workers starts the job. `join` is `enlist` for a player in a world, after the
site `allows` them Assign. A paused job or one waiting for its first crew can be joined.

`CrewRule.minimum` is how many Workers a job needs to start, the `workers` of a stage. A build or advance uses the stage
it works toward, a repair or move the stage the structure stands at, and a Fit upgrade the stage that offers the
upgrade. An unknown type, stage or upgrade needs 0, and a job needing 0 runs with no crew at its listed time.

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

`CrewTallies` samples every loaded worksite every 5 seconds, and on `StructureClaimedEvent`. A tally starts when a job
is first seen unfinished and counts only progress from then on. Each sample splits the progress since the last between
the crew by strength. Time the job is held does not count. Progress made after the whole crew left goes to those who worked, in the same proportions.
`tallies(site)` lists the running tallies, then the last finished one per structure.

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
- Its AI is Post (speed 0.8 along `SettlerSite.wayToWork` while Working with an assignment), Wander (speed 0.6, radius
  12, rests of 5 to 15 seconds, floor check) and Look at nearby player (5 blocks). At its post it faces its work.
- It moves only while a player is within 32 blocks, because the server stops ticking animals further out.
- Bodies are for show. Jobs run on the roster and the clock, and never read where a body is.
- An assignment change replans a spawned body. A right-click attends the player, then calls
  `SettlerSite.interact`.
- `gather` orders every spawned body of a site in a world to a spot.

## Extending it

A new kind of site:

1. Implement `SettlerSite`. Return the loaded `Roster`, write it down in `changed`, and supply `populationCap`,
   `workerCap`, `allows` and `look`.
2. Override `home`, `wayToWork` and `interact` for the world and `table` for rolling.
3. Register it with `SettlerService.register` under the site id.
4. Bind `SettlerPresence.content()` to the site's worlds.

A construction site with crews:

1. Give each `StructureStage` its `workers`.
2. In the `SettlerSite`, return the site's `CrewNumbers` from `crewNumbers`. Report `jobRunning` for a Worker on its crew
   while the job runs and is not held.
3. Return the `CrewRule` from the `ConstructionSite`'s `jobRules`.

Give a site a settler from content with `SettlerGrants.grant`.

## Gotchas

- Departures older than a week are dropped only when someone else leaves.
- A crew is let go when the time is up, not when the structure is claimed. A job Ready to claim has no crew.
- Moving a Worker between crews is two steps: take it off, then join. Joining refuses a busy Worker.
- Tallies live in memory. A restart starts each one again from where its job stands, and a cancelled job loses its
  tally.
- A settler's body is the factory's invulnerable backing entity and its model never flashes hurt, so settlers cannot
  be harmed.
- Presence never moves a body whose chunk is not loaded. It asks for the post again when the body spawns.
