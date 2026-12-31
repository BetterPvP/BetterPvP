# Camps

`world/camp/` is a clan's own place, reached by ship like anywhere else. It is an `OWNED` site whose owner is the
clan id, so the site framework works in numbers throughout.

- `Camps`: the whole of what core is told: which clan a player belongs to, what their camp is built from, and the
  `clan` admission rule. Allies are admitted, because a crew sails as one party and is admitted or refused as one,
  so members-only would strand an ally at sea rather than merely turning them away.
- `Camp`: what is kept between visits: the skin, the `Holding` (core construction's structures and jobs), the
  Wood/Stone/Iron balance and the clan's own rank permissions (null until changed, then a copy of the defaults).
- `CampStore`: reads and writes those records through whatever `SiteStorage` is bound, one write at a time per clan
  at the version the record was read at. A write another server got in first is refused and logged. A record is read
  once, on join. When the server drains, `Camps.onHandoff` writes each camp down before it moves and then forgets it here. Anything that changes a camp calls `changed(clanId)`, `Camps` flushes changed records
  every 5 seconds, and `Clans.onDisable` waits for a final flush.
- `Camps.prepare` runs before a camp world opens. It loads the record and reads the permission grants stored apart
  from it at the same time, then applies the grants to the record. If either read fails, the camp does not open.
- `CampConstruction`: the camp's `ConstructionSite`: holding, ledger, permissions and the overflow drop after a
  demolish.
- `CampConfig`: `configs/camps.yml`: chest capacity, deposit values by item key, overflow items, claim layers and
  default rank permissions.
- `resource/`: `CampResources` (the ledger), `ResourceChests` (points named `resource_chest` in a structure's
  build), `ResourceChestDeposit` (right-click a resource chest to deposit everything it takes, refused whole if over
  capacity), `ResourceOverflow` and `CampResourcesCommand` (`/campresources <wood|stone|iron|all> <amount>`, for staff
  standing in a camp, up to 10,000 each with no check against its capacity, so a demolition can drop the excess).
- `structure/`: `CampStructures` registers every camp structure (code: id, requirements, flags) as a
  `CampStructure` whose numbers (its build with cost, time and Workers, move, repair, demolish refund, icon) come from
  `camps.yml` `structures.<id>`. Everything from the Carpenter on is a stand-in: it is placed, built, moved and demolished
  like the others and does nothing. All stand-ins share their description. `StartingCamp` seeds an empty holding from the skin's `camp_start` perspective
  markers tagged `structure:<id>` (the Dock starts broken).
- `menu/`: `ConstructionMenu` (availability via `ConstructionChecks.unavailable`, hands out blueprints) and
  `CampPermissionsMenu` (leader edits, leader row always allowed). Players reach both only through the Steward.
- `hall/`: the **Steward**, one NPC on the Great Hall's `steward` point. Right-click opens the Great Hall menu
  (`HallScreens`, with `HallPages` for what each page shows): a start page that leads to the camp's resources, the
  structures it can build and its settlers, as dialog screens in `gui/hall_*.json`. The Build page lists every structure
  that can be demolished, two to a page because its art has two cards. Right-click while sneaking opens
  `GreatHallMenu`, the inventory hub that also has Hiring, Crews and Permissions, nested with `BackButton`.
  **No player commands for camp management.** New features get a page under the Steward. A settler's portrait is drawn
  from the texture its skin blueprint wears, which `settlers.yml` `portraits` names where the two differ.
- `settler/`: the camp's settlers. See **Settlers** below.
- `protection/`: `CampGrounds` covers the camp world with one zone (priority 1, adventure) whose `CampGroundsRule`
  denies breaking and placing and lets only members open containers, plus one zone over `farm` cuboids (priority 2,
  survival for members) where members plant and harvest crops. Resource nodes and the dock sit above both and keep
  their own rules. `CampProtectionListener` stops explosions, fire, decay, mobs, trampling and bone meal changing the
  land, and sends the denial message.
- `CampRespawn`: every clan member respawns at their own camp's Barracks (the build's `respawn` point, broken or
  not), wherever they died. A camp loaded here takes them straight there. Otherwise they respawn normally and are
  sent with `Placement.send(player, handle, "barracks")`, a named landing core's `SiteLandings` resolves on the
  camp's server. Players without a clan, and members whose camp cannot be reached, go to the main spawn (site
  `spawn`) through `Placement` when this server holds no instance of it, and respawn normally when it does.
  `CampArrivalNotices` lists structures ready to claim, needing repair or disabled when a member
  arrives. Allies get their own row in the permissions menu (actions plus container access), stored on `Camp`.
- `CampDepartures`: a member who leaves or is kicked while in the camp is sent to the main spawn through `Placement`,
  and so is everyone inside when the clan disbands. Its world closes once they are out of it, or after 10 seconds. A kick made on another server reaches
  this one as `ClanMemberRemovedElsewhereEvent`, which `ClanChangeFeed` fires.
- Structures, jobs, item storage, disabling and self-repair: see `core-construction.md`.
- A camp structure has one build, with no stages and no upgrades. What a saved camp holds that nothing reads, such as the
  stage a structure stood at and the upgrades it was given, stays in `unread` on `Camp` and `PlacedStructure` and is
  written back as it was. The `upgrade_spot` and `item_chest` datapoints
  are marked in the published builds and read by nothing.
- `storage/LockboxReturn` puts items saved in a Storehouse's lockbox into its chests when the camp opens, leaving out the
  resource chests. What does not fit stays saved for the next time, and drops if the Storehouse is demolished.
- The ship: a camp map marks a `ship_berth`, and `ShipsFeature` moors `ship1` at every camp berth that names no
  `structure:`. `CampNavigator` stands a navigator between the map's `ship_arrive` point and the berth, unless the map
  places an `npc_navigator` of its own. The ship is there whatever state the Dock is in.
- `CampContent`: `CampGrounds`, the dock, `CampNavigator`, core's `BuildZones` (cuboids named `build_zone`), `StartingCamp`,
  `StarterCrew`, core's `StructureViews`, `LockboxReturn`, core's `SettlerPresence`, the Steward and `DockArrivals`, in that order.

**The world is derived, the record is not.** A camp is a `slime:` site, so with Polar installed its world is built in
memory from the skin's `.polar` file each time it opens and nothing is saved from it. A camp world is built from a template and can be rebuilt from one at any
time, so nothing that has to survive that lives in its blocks.

## Settlers

`settler/` is the camp side of core's settler framework. Rosters, rolling, crews and bodies work as
`core-settlers.md` describes. The numbers are in `configs/settlers.yml`, read by `SettlerConfig` (caps, crew numbers, looks, the starting
Worker) and `RecruitConfig` (arrivals, the hiring board, milestones).

- `CampSettlers`: the camp's `SettlerSite`. The roster and recruiting state live on the `Camp` record.
  - A camp with a standing Great Hall can have `population.settlers` settlers (6), and one without has none.
    A disabled hall or one needing repair still counts.
  - The Worker cap is how many of them can be Workers: `population.workers` (2) with a standing Great Hall, plus
    `population.workshop-workers` (1) with a standing Workshop. A camp over either cap keeps the settlers it has.
  - Settlers gather at the Great Hall's `settler_home` point, or just above the hall without one. Workers work around the structure whose crew they are on.
  - `WorkRing` places a crew on a rectangle 2.5 blocks outside the structure's bounds. Each Worker
    keeps its own spot while on the crew, moved along to where there is ground. The way there follows the rectangle, so
    nobody walks through the build. A Worker with no way round on dry ground wanders instead.
  - A Worker's job is running while it is on the crew and the job is neither finished nor held.
  - Permissions are `CampPermissions` per rank (`camps.yml` `permissions.settlers`). The leader may do everything and
    allies nothing. Clicking a settler opens its card.
  - The look is `default`, overridden by the kind's, overridden by its rarity's. Where `skin` is a list, a settler gets one
    by its id, so nothing is saved, and a skin added to the list only changes the settlers who get that one. A
    look whose model is not installed falls back to `default`, and one whose skin is not wears the default skin.
- `StarterCrew`: the first time the world opens with a standing Great Hall, the camp gets `starting-settlers` (one
  common Worker, enough to repair the Dock) and is marked.
- `CrewNotices`: members in the camp are told when a job is placed or pauses waiting for a crew, with the Workers it needs.
- `SettlerModels`: dresses NPCs that look like settlers without being on the roster, such as the Steward and Dock
  candidates.
- `recruit/`: `CampRecruitment` settles each minute. Boats land at a working Dock every `arrivals.every-hours`, and
  their candidates wait `wait-hours`. Milestone settlers wait at the Dock with no limit. The Steward's hiring board
  rolls again every `refresh-hours` or for a fee. Hiring checks the Hire permission and room for the kind, then takes the price
  through `CampCoins`. `DockArrivals` stands candidates in a ring around the `settler_arrival` point,
  and only members can open their card. A boat fires `SettlerBoatEvent`.
- `prosperity/`: `CampProsperity` is the sum of each settler's rarity value (`prosperity.values`). It is written to the `ProsperityStore` (`DatabaseProsperityStore`, table
  `camp_prosperity`) every 10 minutes by the server holding the world, and deleted when the clan disbands.
  `ProsperityStanding` is a stored value with its daily snapshot. `ProsperityLeaderboard` ranks the top 10 from the
  store every 10 minutes, so unloaded camps rank too.
- `menu/`: `SettlerCards` opens a settler's `SettlerCardMenu` (identity and kind, nothing to
  click but Back) and a candidate's `CandidateMenu` (Hire, Reject). `CrewMenus` opens `CrewJobsMenu` (every unfinished
  job) and `CrewMenu` (the crew, free Workers to add, how many it has and needs, speed, and how many are missing, Paused or the time left), only inside the camp.
  `SettlerItems` and `SettlerTags` are the shared items and tag glyphs. Action buttons check the rank's action and
  add the not-allowed line without it. `CandidateMenu`, `CrewJobsMenu`, `CrewMenu` and
  `SettlerCardMenu` are package-private.
- `command/`: `SettlerCommand` with `/settler list <clan>`, `grant <clan> <rarity> [worker|resident] [source] [detail]`
  and `dismiss <clan> <id>` for staff (admin by default), helped by `SettlerCommands`. `grant` rolls through core's
  `SettlerGrants`. `dismiss` matches an id prefix and removes as a dismissal, even off a running job.

Design and phased plan in Outline under **Engineering**.
