# Network Layer

The network is servers split by role, a pair of Velocity proxies in front of them, and a few standalone services that
each own one kind of record. They talk over NATS and keep what must survive in Postgres. A single server with role
`all` and no NATS still runs everything on its own.

| Piece | Job | Lives in |
|---|---|---|
| Servers | Play, one role each | `core`, the plugins, the server image |
| Proxies | Hold connections, route joins through Placement, claim accounts in Sessions | `proxy`, the proxy image |
| Placement | Decides which server hosts a camp or an instance and holds it as a lease | `placement-service` |
| Sessions | One server owns a player at a time | `sessions`, `sessions-service` |
| Clans | The only writer of clans, members, ranks, alliances, territory and camp permissions | `clans-protocol`, `clans-service` |
| Ledger | The only writer of coins, player and clan balances alike | `ledger`, `ledger-service` |
| NATS | Message bus, request and reply, key-value buckets for the directory and leases | |
| Postgres | Everything that must survive | |

The rules every piece follows:

- One writer for each kind of record. The host of a camp is the only writer of that camp's record.
- The bus carries only messages that are safe to lose. Anything that must survive is written to Postgres first, and the
  message says what to re-read.
- With NATS or Postgres unreachable, a server keeps its players playing and refuses anything that crosses servers.
- Nothing important lives on a pod's disk. Code is in the image, worlds in the asset store, state in Postgres.

## Roles

Every server runs the same image. `BPVP_ROLE` picks the role when the server starts: `spawn`, `resource`, `camp`,
`dungeon`, `event` or `all`. Unset, blank or unknown means `all`. `RoleGate.current()` reads it once, and the same
`RoleGate` is a core service, so features take it through their constructor.

| Role | Runs |
|---|---|
| `spawn` | Spawn, where a player in no clan joins |
| `resource` | The shared open world, resource nodes, the main auction house |
| `camp` | Many camps, each a slime world |
| `dungeon` | Dungeon instances |
| `event` | Events |
| `all` | Everything on one server, for development and playtest servers |

A feature declares where it runs with `@RunsOn(ServerRole.CAMP, ...)` on a class or a `package-info.java`. The
nearest declaration wins, class first, then enclosing class, then the package upward. Undeclared means every role,
and `all` installs everything. Listeners and their ticks, commands, plugin adapters, leaderboards and reloadables are
gated through `Adapters.canLoad` and `CommandLoader`. Items, smart blocks and `@Config` binding load on every role,
because players carry that data between servers. To make a feature camp-only, add `@RunsOn(ServerRole.CAMP)` to its
`package-info.java`. Roles never get their own config keys.

The image also leaves out whole plugins a role has no use for (`docker/server/roles.json`). A camp server has no
Store, Dungeons or Events.

## The build server

Builders work on servers of the role `build`, which run none of the game plugins. The proxies answer for them, since
Core is not there: `proxy/buildserver` handles `/server build`, `/send <player> build` and `/leave`, and passes every other
`/server` and `/send` on to the game server. A proxy asks Placement for a `build` server every five seconds until one is
up, for four minutes at most.

Permissions are Velocity's, so a permission plugin on the proxies grants them. Core ranks do not count.

| Permission | Allows |
|---|---|
| `betterpvp.build.join` | `/server build`, and joining the build server any way |
| `betterpvp.build.send` | `/send <player> build`, which lets that player in for one visit. It takes no `all` |

`BuildListener` checks every connection to a server of that role, so `/server`, a transfer or a reconnect gets nobody
past it. Without a permission plugin nobody gets in.

## Transports

`framework/net/` is how servers talk to each other, with nothing above it knowing what carries the messages.
`MessageBus` has two primitives. `publish` announces something every server acts on for itself, and `request` asks and
collects the replies that arrive before a timeout. `subscribe` handles a topic, `answer` responds to questions on one.
`BusMessage` is a topic plus a flat map of strings, because every transport can carry those.

The seams are independent, because a network can carry messages one way, hold shared state another and move players a
third.

| Seam | Question | Ships as |
|---|---|---|
| `MessageBus` | How do servers talk? | `nats`, `proxy` |
| `SiteDirectory` | What exists across the network? | `nats`, `local` |
| `PlayerTransfer` | How does a player cross servers? | `proxy` |
| `SiteHosts` | Which server hosts a site? | `service`, `directory` |

`NetworkLayer` resolves each one once, by name, from config, and is the only class that chooses:

```yaml
core:
  network:
    bus: auto        # auto | nats | proxy | <a name you registered>
    directory: auto  # auto | nats | local | ...
    transfer: auto   # auto | proxy | ...
    placement: auto  # auto | service | directory | ...
    sessions: local  # local | nats
  nats:
    enabled: false
    url: nats://127.0.0.1:4222
    token: ""
    prefix: bpvp     # subjects and bucket names start with this
    replicas: 1      # copies of each directory bucket, 3 on a NATS cluster
```

`auto` takes NATS when it can run. Without it a server runs on the proxy bus
and the local directory, exactly as a single `all` server always has. To integrate with another network, register
implementations against `NetworkTransports` during startup and name them in config, with no edit to core:

```java
transports.registerBus("theirs", () -> new TheirBus(...));
transports.registerTransfer("theirs", () -> new TheirTransfer(...));
```

A factory returning `null` means "cannot run here", which is how NATS withdraws when it is not configured. A config
name nobody registered logs a warning and falls back. The NATS
client is shaded to `me.mykindos.betterpvp.nats`. `docker/docker-compose.yml` runs a local NATS with JetStream on port 4222.

Handlers run off the main thread on every transport. Anything touching a world or a player schedules it. Every
transport runs the same `MessageBusContract` test suite.

`SiteDirectory` is a store rather than a pipe. Two servers can ask for the last place in an instance at the same
moment, so the check and the taking are one step nobody can interleave with. `NatsSiteDirectory` does it with a
compare-and-set on a JetStream key, and `LocalSiteDirectory` is a network of
one. Servers advertise what they hold on a heartbeat (`SiteAdvertiser`, every 10 seconds) and entries carry a time to
live, so a server that dies stops renewing and its instances disappear with nothing to clean up. Real occupants and
seats held for parties in transit are counted separately.

`PlacementProvider` picks `NetworkPlacement` when `SiteDirectory.isShared()` and `LocalPlacement` otherwise. Networked
locating resolves an instance this server holds, then one another server holds with room, then a new one on the
server `SiteHosts` picks. An owned site goes wherever `SiteHosts` says holds it. `service` asks the Placement service
and is chosen when NATS is up. `directory` is the sticky host and the emptiest server. An empty answer means nobody
could decide, and the party stays put. Sending across servers records the arrival in the directory and hands the
player to the proxy.

`Arrivals` decides what happens to every player who joins a server, from the arrival the sender recorded. A direct
arrival, which `/server` and `/send` write, leaves staff on the server and opens nothing. An arrival for an unowned
site on this server opens it here. Any other arrival goes through `Placement.locate`, so a camp always opens on the
server holding its lease and a stale or misdirected arrival moves the player there instead. A player who cannot be
put where their arrival says is sent home through `placement.join`, and to Spawn when home is the place that failed.
On a camp server of a network, a player with no
arrival is sent home the same way. Everywhere else a player with no arrival is left to `Residency`.

Resource, camp and dungeon servers start on the `void` world, so that is where a player with no other place stands, as
does one whose world closed under them. `VoidWorldListener` sends them to Spawn once they have been there for 15
seconds, and tries again every 15 seconds if that fails. Operators and players waiting out a respawn hold stay. The
world each role starts on is in `docker/server/default-worlds.json`.

`LoginArrivals` claims the arrival while the player is still logging in, so a player sent to a site this server holds
spawns in it. A login goes through these steps in order:

1. `AsyncPlayerPreLoginEvent` at `LOW`: the arrival is claimed. For an unowned site sent to this server, or a camp
   whose lease `Placement.locate` says this server holds, the instance starts opening or waking.
2. `AsyncPlayerPreLoginEvent` at `HIGHEST`: `PlayerHandoffListener` claims the session, while the world opens.
3. `AsyncPlayerPreLoginEvent` at `MONITOR`: the login waits for the instance until 8 seconds after it began. The
   landing point is chosen on the main thread once the instance is ready. A login that cannot wait that long is let
   in anyway. A login turned away puts the arrival back and gives up its seat in the instance.
4. `AsyncPlayerSpawnLocationEvent`: a player whose landing point is ready spawns there, and their stored position is
   not applied on join. `Residency` places only a player whose login claimed no arrival. `CoreWorldListener` runs
   first and puts a player the server has no file for at its spawn, for either of them to replace.
5. `PlayerJoinEvent` at `LOWEST`: `PlayerHandoff.join` puts the stored state on the player.
6. `ClientJoinEvent`: `Arrivals` takes the arrival from `LoginArrivals`. A player who spawned in their site only gives
   back the seat held on the way. Any other player is landed, redirected or sent home as above.

An arrival for another server, or a camp whose lease is held elsewhere, opens nothing during login.

## NATS wire format

Servers and services speak the same format. The plain Java module `network-protocol` holds it with no Bukkit:
`Subjects`, `NetworkEnvelope`, `EnvelopeCodec`, `DirectoryKeys`, `PlacementMessages` and `PlayerRoster`.

**Subjects.** A bus topic travels on `<prefix>.bus.<topic>`, for example `bpvp.bus.chat.private`. A topic is
dot-separated tokens of letters, digits, `_` and `-`. A service listens to the exact subjects it serves, or to
`<prefix>.bus.>` for everything.

**Envelope.** Every message body is UTF-8 JSON:

```json
{"v":1,"topic":"chat.private","origin":"Clans-1","correlationId":"6f1c...","reply":false,"payload":{"to":"Tester"}}
```

| Field | Meaning |
|---|---|
| `v` | Format version, currently 1 |
| `topic` | The `BusMessage` topic, the same as the subject's tail |
| `origin` | The server or service that sent it |
| `correlationId` | Set on a request and copied onto its replies. Left out on a plain publish |
| `reply` | `true` on an answer |
| `payload` | Flat object of string to string. Keys starting with `net.` are the bus's own and are dropped on send |

Readers ignore fields they do not know.

**Publish.** A NATS publish on the topic subject with no reply subject. Every subscriber gets it, the sender included.

**Request and reply.** A request is a publish on the topic subject with a NATS reply subject. A server asks with
`_INBOX.<bus id>.<correlationId>` and collects every reply that arrives before its timeout, so several servers can
answer one question. An answerer publishes its reply envelope, `reply: true`, to the message's reply subject.
Something that wants one answer, such as the ledger client, asks with an ordinary `connection.request(...)` and takes
the first. Replies are matched by reply subject, so a reply without a `correlationId` still lands. Staying silent is a
valid answer.

**Directory.** JetStream key-value buckets, one value per key, each value a flat JSON object of strings:

| Bucket | Key | Fields | Expires |
|---|---|---|---|
| `<prefix>-instances` | `<site>.<owner>.<instance uuid>` | id, site, owner, server, world, ready, occupants | 30s after the last heartbeat |
| `<prefix>-servers` | `<server>` | server, players | 30s after the last heartbeat |
| `<prefix>-reserved` | `<instance uuid>` | seats | 60s after the last change |
| `<prefix>-arrivals` | `<player uuid>` | instance, site, owner, server, world, landing, seated, direct | 60s |
| `<prefix>-hosts` | `<site>.<owner>` | server | never |
| `<prefix>-leases` | `<site>.<owner>` | server, placed | see Placement |

Site ids and server names in keys are escaped by `DirectoryKeys.token`. Letters, digits, `_` and `-` stay, and every
other UTF-8 byte becomes `=` and two hex digits. Seats are taken by reading `reserved` and writing it back against
the revision read, retrying on a conflict. A host is claimed with a create that fails if the key exists. An arrival
is claimed by deleting it against the revision read.

**Topics.**

| Topic | Shape | From, to | Payload |
|---|---|---|---|
| `placement.place` | request | server or proxy, Placement | site, owner, owned, asker |
| `placement.prepare` | request | server, Placement | site |
| `placement.release` | request | draining server, Placement | site, owner, server |
| `session.claim`, `session.release`, `session.heartbeat` | request | server, Sessions | |
| `session.login`, `session.logout`, `session.proxy-heartbeat` | request | proxy, Sessions | |
| `clans.mutate` | request | server, Clans | one change |
| `clans.changed` | publish | Clans, servers | the clans to re-read |
| `clans.alert` | publish | server, servers | clan, message, sound |
| `ledger.post`, `ledger.open` | request | server, Ledger | movements and a reference |
| `ledger.balance` | publish | server, servers | a player's or clan's balance after a posting |
| `presence.online`, `presence.offline`, `presence.roster` | publish | proxy, everyone | see Proxies |
| `chat.*`, `stats.leaderboard` | publish or request | server, servers | see Reach across servers |

## Placement

The Placement service is `placement-service`. It answers
`placement.place` in queue group `placement`, so one replica answers each ask.

| Request field | Meaning |
|---|---|
| `site` | Site id |
| `owner` | Owner id, `0` for none |
| `owned` | `true` for an owned site such as a camp |
| `asker` | The server or proxy asking |

The reply carries `outcome` and `server`, or `outcome: unavailable` and a `reason`.

| Outcome | Meaning |
|---|---|
| `hosted` | A live lease already names the server |
| `placed` | The fullest running server with a free slot |
| `allocated` | No server had room, so a `GameServerAllocation` brought up a new one |
| `prepared` | The answer to `placement.prepare` |
| `released` | The answer to `placement.release` |
| `unavailable` | Nowhere could take it |

An owned site holds a lease in `<prefix>-leases`. Only Placement writes it, against the revision read, so two asks for
the same site settle on one server. The host renews it by advertising an instance of the site in `<prefix>-instances`,
which its heartbeat already does. An unadvertised lease lapses `lease_ttl_seconds` (60) after the later of when it was
written and when Placement last reconnected to NATS, so time with NATS unreachable never counts and a lease never moves
while NATS is down. A site that is not owned gets a server for one new instance and no lease.

A draining host releases a lease with `placement.release` once it has saved the site. Placement drops the lease if it
still names that server and gives that server nothing new for ten minutes, so the site opens somewhere else at once.

Free slots come from the Agones counter named in `[placement.fleets.<role>]` on Allocated GameServers of that fleet,
as `capacity - count`. Camps count `camp-slots`, hubs count `players`. `[placement.sites]` maps a site id to its role. It
matches each site's `role` in `sites.yml`, which is where its ready instances are kept.

A fleet with `scale_from_zero`, such as `event`, sits at zero. Placement starts a server when one is asked for and none is
Ready, and the ask after it has booted gets it. The answers until then are `unavailable` with `starting` set. While they
get that, proxies and `SiteHosts.awaitHostFor` ask again every half second for up to 2 minutes, so a joining player stays
on the loading screen and travellers stay where they are. The proxy asks a joining client for a cookie each time, since
both ends drop a connection that is silent for 30 seconds. A drain asks once, with `hostFor`, since it can't wait. Such
a fleet keeps to one server, so a full one is plain `unavailable`. With `unwanted_after_seconds`, Placement stops what
it started when nobody has asked for that long. A fleet with `replace_on_rollout = false` keeps the server it has
through a rollout, and the next one started runs the new version. Placement's bundled config sets both for `build`.

A server whose players set out on a voyage sends `placement.prepare`, so the destination's server starts during the
crossing. It starts one when a `scale_from_zero` fleet has none running, and holds no slot or lease for the players.

Placement needs a service account allowed to `list` `gameservers.agones.dev` and `create`
`gameserverallocations.allocation.agones.dev` in its namespace. A site is sent to the GameServer's name, so a server's
name (`core.info.server`) must equal its GameServer name.

## Proxies

A Velocity proxy with `[network] enabled = true` in its `config.toml` joins the network under its pod hostname. A
joining player lands where Placement picks. The proxy asks `placement.join` with the player's id. Placement asks the
Clans service (`clans.membership`) for the player's clan in the newest season of its `realm`, places that clan's camp,
and records an arrival so the camp server puts the player in it. A player in no clan, or whose camp has nowhere to
go, is placed at site `spawn` the same way. A player whose server drains (kicked with a reason keyed `ServerKicks.CLOSING`) or drops (no reason) is asked for
again and moved there. Any other kick disconnects the player with its reason. When
Placement has nowhere, the proxy disconnects the player rather than fall back to Velocity's try list.

The proxy sends the resource packs as soon as a joining client has told it the player's language, without waiting for
Placement, so they load while a server starts. Once the server is there, it holds the player in the configuration phase
until every pack has loaded, because the client closes the pack prompt when it enters a world. The hold lasts 100
seconds at most, less than the 2 minutes a server keeps its claim on a player who hasn't joined. A player still
downloading by then is let in, and one who never answered is disconnected.

Each proxy announces who it has as plain publishes:

| Topic | Fields |
|---|---|
| `presence.online` | player, name, proxy |
| `presence.offline` | player, proxy |
| `presence.roster` | proxy, players as `uuid=name` pairs joined by commas, every 5 seconds |

`PlayerRoster` turns them into one list. A proxy silent for three rosters is taken to be gone with its players. A login
is refused while another live proxy has the account. Otherwise Sessions binds the account to this proxy, which also
settles two proxies letting the same account in at once. When Sessions cannot be asked, nobody is let in. A proxy that
stops releases its players first, so they reconnect through another proxy straight away.

## Sessions and player state

With `core.network.sessions: nats`, one server owns each player at a time. The default `local` leaves logins as they
are on a single server.

`PlayerHandoff` moves a player's state between servers. `PlayerHandoffListener` runs it around logins:

- On `AsyncPlayerPreLoginEvent` the server claims the player with `session.claim` and waits up to 20 seconds for the
  previous owner to release. A claim not granted turns the login away with `core.session.held`.
- A granted claim comes with an epoch. The stored state is fenced at the lease's first version, so the old owner can no
  longer save, and then loaded and put on the player as they join.
- Quitting saves and then releases with `session.release`. A draining server does the same for everyone before it
  moves them.
- Every online player is saved once a minute, and the server heartbeats its leases. A server that crashes loses its
  players when the lease runs out (15 seconds), and its last save wins.

State lives in `PlayerStateStore` (`DatabasePlayerStateStore`, table `player_states`): inventory, armour, offhand,
ender chest, effects, health, food, XP, game mode, held slot and position. Items are stored in our own format, the
item key, the amount and its custom item data, so item uuids and properties come back exactly. Vanilla item data is
not stored. Every save carries a version and a save at an older or equal version is refused.

Velocity connects a player to the new server before it drops them from the old one. A switch where the old server has
not released first waits out the claim, so a server-side transfer calls `PlayerHandoff#leave` and waits for it first.

The sessions service is configured by `SESSIONS_NATS_URL`, `SESSIONS_NATS_TOKEN`, `SESSIONS_NATS_PREFIX`,
`SESSIONS_LEASE_MILLIS` (15000), `SESSIONS_PROXY_TIMEOUT_MILLIS`, `SESSIONS_MAX_WAIT_MILLIS` and `SESSIONS_THREADS`.

## Single writers

**Clans.** The Clans service is the only writer of clans. A server sends each change as `clans.mutate` and the service
applies them one at a time in the order they arrive, then publishes `clans.changed` listing the clans to re-read.

- It covers creating, disbanding, renaming, joining, leaving, kicking, promoting and demoting, alliances, trust,
  enemies, camp permissions, clan properties, core location, banner, vault, mailbox, claims and dominance.
- Promotions and demotions travel as one step up or down, so two at once both count. A player cannot end up in two
  clans by joining from two servers. A chunk another clan already claims is refused.
- Property changes for a clan are gathered for a few ticks and sent together. A server re-reads only what each change
  touched. A vault or mailbox open on a server saves when it closes rather than being overwritten.
- Every server keeps its own copy of the clans. A change the service refuses or never answers is undone by the same
  refresh.
- Camp permissions are kept in `clan_camp_permissions`. The server hosting the camp copies each change into the camp
  record.
- The service records a change a clan's log shows in `clan_events`, in the same transaction and with the player who made
  it. Invites, requests and destroyed cores change nothing the service stores, so the server they happen on records
  them through `ClanEventStore`. The clans plugin's migrations create the table, so a server has to start with them
  before the service can write to it.

The clans plugin picks its `ClanWriter` from `RoleGate`. Role `all` writes on the server, every other role writes
through the service. Run one copy of `clans-service`, since a second would lose the ordering. It is configured by
`NATS_URL`, `NATS_TOKEN`, `NATS_PREFIX`, `DATABASE_URL`, `DATABASE_USER` and `DATABASE_PASSWORD`. Dominance travels as a
value, so two kills between the same clans on two servers at the same moment can lose one.

**Ledger.** Every coin movement goes through `Ledger` (`core/framework/economy/ledger/`) as a list of `Movement`s with
a reference. That covers daily rewards, coins dropped and picked up, loot coins, admin give and set, trades, shops, the
auction house, camp spending, clan banks, pillage and auction proceeds paid to a clan.

- `LedgerModule` is the only place the implementation is chosen. Role `all` uses `InProcessLedger`, which keeps
  balances on the server and journals every movement. Every other role uses `ServiceLedger`, which posts to the
  ledger service with `ledger.post` and asks for one answer.
- A reference posts at most once, so an auction listing is bought once even from two servers, and a sale pays out once.
- A shop trade's entry also holds the item's key and the quantity.
- `ServiceLedger.post` opens each held account (a player's or a clan's) the first time this server moves it, with the
  balance this server has for it. Coins that reach an account before it opens are added to that balance, never counted
  in its place. A player's account is also opened when they join, and a clan's when it loads.
- After a posting lands, that server publishes `ledger.balance` for every held account it moved. Each server checks on
  the bus thread whether it holds the account, through the holders given to `Ledger.hold` (players in core, clans in
  `ServiceClanBank`), and only then applies it on the main thread, newest sequence first.
- A referenced posting whose answer is lost is sent again by `PostingRetry`, waiting 1 s and doubling up to 30 s, until
  the ledger answers. It is the only retry layer, so callers handle only posted or refused. A caller can pass a
  "still waiting" callback, such as the `core.ledger.waiting` message.
- While the service cannot be reached, a posting is refused before it is sent, and players see
  `core.ledger.unavailable`. A networked server never falls back to a local ledger.
- Trades wait for the coins to land before handing items over. If the coins fail, nothing moves.

The ledger service keeps its own `ledger` database, answers in queue group `ledger`, and is configured by `LEDGER_*`
environment variables.

## Server lifecycle

`framework/agones/` reports to Agones when `AGONES_SDK_HTTP_PORT` is set, and does nothing otherwise.

- `AgonesLifecycle` marks the server Ready after Paper's startup `ServerLoadEvent`, sends health every 2 seconds and
  labels it with its role. It keeps the `players` counter, or `camp-slots` on a camp server.
- Camp hosting fires `CampSlotsChangedEvent(hosted, capacity)` whenever the number of open camps changes. A capacity
  below 0 means `core.agones.campSlots` (10).
- A drain starts on SIGTERM or `ServerDrain.drain()`. It refuses logins, fires `ServerDrainEvent` (save here), saves,
  sends everyone left to `core.agones.drainTarget` (`hub`), then shuts down once empty or after
  `core.agones.drainSeconds` (30).
- `DrainRoute` sends on the players no listener claimed. A spawn or resource server sends them to another server of its
  role, and a dungeon or event server to a resource server. A camp server sends each one home through
  `placement.join`, so they arrive with an arrival recorded.
- A listener claims players on `ServerDrainEvent` to move them itself, and the drain leaves those out. That is how a
  camp server hands its camps and their players to another server, described in `docs/systems/core-sites.md`.

## Reach across servers

Some things are written to reach a person rather than a place, so they follow whoever they are addressed to.

**Chat.** A channel says what names it elsewhere with `IChatChannel.getNetworkKey(sender)`. Empty, the default, keeps
it on this server. A key is enough for another server to work out its own audience without the sender being there, so
clan and alliance chat carry the clan id and staff chat carries nothing. `NetworkChat` publishes what was said, and
the receiving server hands it to the ordinary `ChatReceivedEvent` pipeline, so a message from elsewhere still picks
up the clan colours, the skill hovers and the recipient's ignore list. `ChatReceivedEvent.getPlayer()` is null for one
of those, since only the sender's `Client` is known on this side.

The far side answers with `NetworkChannels`, which each module registers into for the channels it owns:

```java
networkChannels.register(ChatChannel.CLAN, clanId -> membersOf(clanId));
```

**Private messages.** `PrivateMessages` is the whole of `/msg` and `/r`. A recipient on this server is written to
directly. Anyone else is asked for over the bus, and the server holding them delivers and answers, which is also how
the sender learns whether the name they typed is online anywhere. Administrating staff read what passed through their
own server. Being on another site hides nobody from this, since a private message is addressed rather than perceived,
and only vanish does.

**Leaderboards.** A leaderboard reads its rows from the database, so only the copy each server holds between refreshes
is local. `LeaderboardSync` announces which leaderboard moved and the servers told re-read it. What travels is the
name, never the standing.

**Clan alerts.** `ClanAlerts` tells the online members of a clan something on every other server.
`clans.alert` carries the clan id, the message as Gson JSON and an optional sound. A pillage starting goes out this way,
after the server it starts on has told everyone there.

**Respawn.** A clan member who dies anywhere respawns at their own camp's Barracks, sent through Placement. Players
without a clan, and members whose camp cannot open, go to the main spawn (site `spawn`) when this server holds no
instance of it. See `docs/systems/clans-camps.md`.

## Image and cluster

**Image.** `.github/workflows/server-image.yml` builds `ghcr.io/betterpvp/server`, tagged with the full commit, the
short commit and the branch name. It starts as the role in `BPVP_ROLE` and leaves out the plugins `roles.json` drops.
Paid and third-party plugins come from the plugin store and `plugins.json`, each checked against its checksum, so the
`server` package stays private. Polar is on every role.

The entrypoint reads `BPVP_ROLE`, `BPVP_SERVER_NAME` (falling back to `SHULKER_SERVER_NAME`, then `HOSTNAME`),
`BPVP_DB_HOST`, `BPVP_DB_NAME`, `BPVP_DB_USER`, `BPVP_DB_PASSWORD` or `BPVP_DB_PASSWORD_FILE`, `BPVP_DB_POOL`,
`JAVA_OPTS`, `SERVER_ARGS` and the `ASSETS_*` variables. Any other config key is set with `BPVP_CONFIG_SET`, one
`<file> <yq path> <value>` per line. The server lives in `/data`, files in `/config` are copied over it and `${CFG_*}`
is filled from the environment, which is Shulker's layout. Build assets are pulled before Paper starts: every structure,
and the models and worlds that `docker/server/models.json` and `worlds.json` list for the role.

`.github/workflows/service-images.yml` builds `ghcr.io/betterpvp/<service>` for each service through
`docker/service/Dockerfile`, and `ghcr.io/betterpvp/proxy`, which is Velocity with the proxy plugin. Its start script
writes the plugin's config from the environment.

**Cluster.** `deploy/up.sh` brings up the whole network on a local k3d cluster: Agones, Shulker, a three-node NATS with
JetStream, CloudNativePG Postgres, two proxies on `localhost:25565`, a fleet per role and the services. `deploy/down.sh`
removes it and `deploy/check.sh` checks it. `ROLES` and `SERVICES` start only part of it.

- Everything lives in namespace `bpvp`. NATS is `nats://nats:4222`, prefix `bpvp`, three bucket replicas. Postgres is
  `postgres-rw:5432`.
- Each role's fleet (`deploy/manifests/fleets.json`) declares both counters. Spawn runs 1 to 2, resource exactly 1, camp
  and dungeon keep a ready spare, event starts at 0.
- Shulker's own fleets are templates kept at 0, because Shulker resets replicas on every reconcile. `up.sh` copies each
  into a fleet that carries the replicas, buffers, counters and health. Proxies still find servers by label.
- Servers get a 3 GiB limit with a 60% heap and a 45 second stop grace for the drain. Health thresholds stay loose.
- `deploy/manifests/services/` holds Placement (`placement-service`, with its RBAC and `placement-service.toml`),
  the Clans service as one replica, and the Ledger service with its own database. A new service is one manifest there
  plus an entry in `SERVICES`.
- Secrets become Kubernetes secrets from environment variables when `up.sh` runs.
