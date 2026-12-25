# Site Framework

`world/site/` is where places live. A **Site** is somewhere a player can be, and how it behaves is config, not a
subclass. Lifecycle, admission, selection, rejoin, anchorable and dormancy are fields on `SitePolicy`, read from
`configs/sites.yml`. Adding a place is a row in that file. Every server reads the same catalogue, whatever its role,
and `Placement` decides which of them hosts each instance. `min` instances are kept ready only on servers of the site's
`role` (`SitePolicy.readyOn`), which matches the role in Placement's `[sites]` map. Any other server opens the site only
for a party sent to it. A single `all` server keeps every site ready.

| Question | File |
|---|---|
| What places exist? | `SiteRegistry` + `sites.yml` |
| Which world does this group go to? | `SiteInstances.locate(SiteKey, Party)` |
| How does a group form before it travels? | `crew/`, with `Crew` and `CrewService` |
| May this party join that instance? Which of several? | `Admission`, `Selection` |
| How is a world cloned, adopted, woken, deleted? | `SiteWorlds` |
| How is a world built in memory? | `SlimeWorlds` + `SlimeWorldLoader` (`PolarWorldLoader`) |
| What survives a restart? | `SiteInstanceStore` (interface, `DatabaseSiteInstanceStore`) + `SiteRecovery` |
| Where does a player appear on login? | `LoginArrivals` and `Arrivals`, then `Residency` for a player nobody sent |
| Whose instance of an owned site is this? | `SiteOwners` + `SiteOwnership` |
| Where is a site's record kept? | `SiteStorage`, bound to `DatabaseSiteStorage` in `SiteModule` |
| Does this run on another server? | `Placement`, and nowhere else |
| Who can this player perceive? | `Presence` |
| Where does a party land inside a world? | `ArrivalPoints` + `ArrivalDistribution` |
| What happens to a server's sites when it stops? | `SiteDrainHandoff` + `SiteInstances.handOff` |
| How many owned sites does this server hold? | `HostedSiteSlots` |

`Residency` decides where a player materialises on login, from two records in `site_residency` (one row per client per
kind, via `ResidencyStore`). The *residence* is the instance they were last in and the spot they stood on, and the
*anchor* is the last site that will have them back. Only a site with `anchorable: true` becomes an anchor, which is why a player
who leaves a released island is never stranded. Both rows are read once while the connection is being configured and
held for the session, so `Residency.fallback` costs no query. Call it whenever a player has to be moved and there is
nowhere obvious to send them.

A player somebody sent is placed by their arrival instead, and `Residency` leaves their login alone. `LoginArrivals`
claims the arrival during `AsyncPlayerPreLoginEvent` and opens the site there when this server holds it, so the player
spawns at the site's landing point (`LocalPlacement.landingIn`) in a world that is already loaded. A site that does not
open within the bound is landed after join by `Arrivals`. The order of a login is in `docs/systems/core-network.md`.

`Presence` answers "who can this player perceive", and is what any list, message or sound meant for "everyone" should
ask. Two players perceive each other when they are in the same world, which is enough because one instance holds one
world. Two parties on separate copies of a site are in separate worlds, and so is a crew at sea. Entities need no
handling, since a player in another world is never sent to the client at all. The tab list is the exception and
`PresenceListener` owns it, listing and unlisting on join and world change. Perception is not visibility. A vanished
player is still perceived and still receives chat. Presence is per server. What reaches a person on another server
goes over the bus, described under "Reach across servers" in `docs/systems/core-network.md`.

## Crews

`world/site/crew/` is how a group forms before it travels. A `Crew` holds a `Party` rather than duplicating one. The
party is the roster, and the crew is the assembly around it: where it is gathering, what it holds, who has asked to
come aboard, and whether it has left. Membership replaces the party rather than editing one, since a party is
immutable, so what `Placement.locate` is handed at departure needs no conversion and cannot change under it.
`CrewService.depart` freezes the roster, which is what makes party-first allocation race-free.

`CrewService` knows nothing of Bukkit, and nothing of what the group is gathering on or who counts as a friend. It is
handed decisions ("this player may join outright") and answers what the roster becomes, so every membership rule is
testable without a server. The assembly point is an opaque id plus a world name, which a caller fills in with whatever
it gathers on. Turning physical presence into membership belongs to the feature. `clans/world/ship/crew/` is the
ship's version of that.

## Owned sites

An owned site has one instance per owner, and `SiteKey` carries that owner as a plain `long` so core never learns
what an owner is. The module that does implements `SiteOwnership` and registers it:

```java
owners.register("camp", ownership);   // ownerOf(player) -> which instance is theirs
```

The same interface answers `templateFor(key)`, which is what an owner's world is built from when they get to choose.
Answering empty means "no choice", not "the site's default". A world already on disk is then left exactly as it is. That matters because a record that has not finished loading would otherwise read as a choice and
rebuild somebody's world out from under them. `SiteWorlds` records what a folder was built from inside the folder
itself, so a changed answer rebuilds it and an unchanged one does not.

A site whose `world` block says `slime:` instead of `own:` is owned the same way, one world per owner, but its world
is built in memory. `SlimeWorlds` reads `<template>.polar` once and keeps the bytes, copies
the files beside Minecraft's own from the `<template>` folder (Mapper data, a terrain mask) into the world's folder,
and has `SlimeWorldLoader` build the world. Closing it unloads without saving and deletes that folder, so a dormant
slime world holds nothing. Without Polar installed, or without a `.polar` file for the template, the site is kept on
disk exactly as `own:` is.

Template names such as `templates/camp` are folders in the server's own folder (`UtilWorld.getTemplateRoot`), next to
`plugins/`. The world container is `worlds/`, so `/world` doesn't list a template and nothing can load one by name.

`SiteStorage` is where a site's record lives, everything about an instance that its world does not hold by itself.
It is bytes as far as core is concerned, since only the module that wrote a record knows what is in it. Records are
rows in the `site_records` table (`DatabaseSiteStorage`), so any server can open any record. Every record carries a
version. A read answers a `SiteRecord` (the bytes and their version) and a write names the version it was read at,
`0` for a new record. A write at any other version fails with `StaleSiteRecordException`, so a record written by
another server since is never overwritten. `LocalSiteRecordImport` moves records left under `plugins/Core/sites/`
into the table on the first start and renames the folder to `sites.imported`. Like every store, it is an interface
bound in `SiteModule`, and another network swaps the binding. No registries or config keys choose stores.

`SiteOpenTimer` times every provision and wake in three stages: `prepare` (the owner's `prepare`), `world` (building
or loading the world) and `content` (the world's `WorldLoadEvent`, where world content is installed). Each open logs
one line with the three times and records them in the `bpvp.site.open` timer, tagged `site` and `stage`, which
Prometheus scrapes as `bpvp_site_open_seconds` once `ServerMetrics` is serving.

`SiteInstanceDormantEvent` fires once an instance's world has closed, which is the last moment anything inside it
can have changed and therefore where a record gets written down.

`menu/navigation/` is the generic "pick somewhere to go" menu: a `Destination` is a name, an icon and what choosing
it does, `DestinationProvider` supplies the ones a player is offered, and `NavigationMenu` renders them. It holds no
opinion about where the player ends up or how long arriving takes, so a destination that teleports and one that
starts a journey ending minutes later are the same thing to it. Whatever refuses the choice, such as a combat check,
belongs to whoever opens the menu.

Ships, crews and oceans are game fiction and live in `clans/world/sailing/`.

## Across servers

With a shared directory an owned site lives on whichever server holds its lease in Placement, and its record lives in
Postgres, so any server can open it. The lease, the directory buckets and the Placement messages are in
`docs/systems/core-network.md`. With the local directory, as on a single `all` server, none of this runs and sites behave as
they always have.

**Hosting.** `HostedSiteSlots` counts the owned instances this server holds that are not dormant, checking every
second, and fires `CampSlotsChangedEvent` when the count changes. While the server drains it reports no free slots.

**Draining.** `SiteDrainHandoff` listens for `ServerDrainEvent` and moves every owned site this server holds to another
server, in this order for each one:

1. The players inside are claimed on the event, so the drain does not send them to the hub.
2. `SiteInstances.handOff` closes the world with everyone moved out and fires `SiteInstanceHandoffEvent`. Its listeners
   hand their record writes to `waitFor`, and the hand-off waits for all of them.
3. The lease is released through `SiteHosts.release`.
4. The site is located again through `Placement`, and its players are sent there.

Anyone whose site cannot be placed goes to the drain target. Nothing changes a site after its record is written, so
the next server opens it whole.

**A host dying.** A server that dies stops advertising its instances, and its leases lapse within a minute. The next
ask for one of its sites places it somewhere else, which opens it from Postgres. `Residency` sends a player who
reconnects after that with no arrival back to their site. It does so only when the residence was recorded on another server and the
instance is not held here, so a reconnect to the same server is unchanged.
