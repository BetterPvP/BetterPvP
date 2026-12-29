# Local cluster

Production runs on k3s across several machines, see [NODES.md](NODES.md).

One command sets up a box: a k3d cluster, its secrets and Argo CD. Argo CD then installs everything below from `camps/main` and keeps it in sync, so a change to `deploy/` alone applies once merged there. New images wait for the `Roll out the network` action. `camps/main` stands in for `master` until the camps update merges into it. `BPVP_REVISION` and the workflow triggers move to `master` then.

| Piece | Version |
|---|---|
| k3s | v1.34.13-k3s1 |
| Argo CD | chart 10.20.0 |
| Agones | 1.62.0 |
| Shulker | v0.13.0 |
| NATS | chart 2.15.3, 3 nodes with JetStream |
| CloudNativePG | chart 0.29.2, one Postgres instance |
| Velocity | 2 proxies with the BetterPvP proxy plugin, on `localhost:25565` |
| Paper | the server image, one fleet per role |
| Services | Placement (`placement-service`), `clans-service`, `ledger-service`, `sessions-service` |
| kube-prometheus-stack | chart 94.2.0: Prometheus, Grafana, Alertmanager |
| Loki | chart 7.7.0, one process |
| Alloy | chart 1.16.0, one per node |
| Headlamp | chart 0.46.0 |

## Needs

Docker, `k3d`, `kubectl`, `helm` 4.1.3 or newer, `jq`, and Python for `check.sh`.

Each Paper server uses about 2.2 GB, and the rest of the cluster about 2 GB. Every role at once needs Docker to have 12 GB or more. With less, start a few roles at a time with `ROLES`:

```bash
ROLES="spawn resource" deploy/up.sh
ROLES="camp dungeon event" deploy/up.sh   # stops spawn and resource
```

## Up

```bash
GHCR_USER=<github user> GHCR_TOKEN=<token with read:packages> deploy/up.sh
```

It creates the cluster `bpvp`, the secrets and Argo CD, and hands the rest to Argo CD. Servers take a few minutes to start, then join at `localhost:25565`.

Run it again only to change a setting below. A setting given once stays until a later run changes it, because `up.sh` keeps them in the `platform` Application in the cluster. Nothing about one box is in git.

| Variable | Default | What it is |
|---|---|---|
| `BPVP_TAG` | the commit CI pushed last | Pins every image to one tag CI pushed. A full commit SHA (`git rev-parse <commit>`) also renders the charts from that commit, and a short SHA is refused. `ci` follows CI again and puts the charts back on the revision the box followed before |
| `BPVP_REVISION` | `camps/main` | The branch Argo CD follows. A pushed branch, to try its manifests |
| `BPVP_REPO` | `https://github.com/BetterPvP/BetterPvP.git` | The repository Argo CD follows |
| `SERVICES` | `placement-service clans-service ledger-service sessions-service` | The services to run |
| `BPVP_BUILD_LOCAL` | | `1` to build every image from this checkout and run those, see below |
| `BPVP_SKIP_BUILD` | | `1` with `BPVP_BUILD_LOCAL` to reuse the images it built last |
| `PLUGIN_DIR` | | With `BPVP_BUILD_LOCAL`, a folder holding the `plugins.json` jars that have no url |
| `FORWARDS` | `1` | `0` to leave out the port forwards that `up.sh` sets up when it runs as root with systemd |
| `REPO_BRAUW_READ_USER`, `REPO_BRAUW_READ_PASSWORD` | | With `BPVP_BUILD_LOCAL`, a login for our private Maven repository, which holds Golem. Ask the maintainer for one |
| `GHCR_USER`, `GHCR_TOKEN` | | A GitHub login that can read the image. Save the token with the team's secrets |
| `ASSETS_BUCKET`, `ASSETS_AWS_ACCESS_KEY_ID`, `ASSETS_AWS_SECRET_ACCESS_KEY`, `ASSETS_RESTIC_PASSWORD` | | Read-only build assets access. Unset, servers start without worlds, structures and models |
| `BUILD_STORE_REPOSITORY`, `BUILD_STORE_AWS_ACCESS_KEY_ID`, `BUILD_STORE_AWS_SECRET_ACCESS_KEY`, `BUILD_STORE_RESTIC_PASSWORD` | | Where the build server keeps builds, see [The build server](#the-build-server). Unset, no build can be made or opened |
| `ASSETS_PUBLISH_AWS_ACCESS_KEY_ID`, `ASSETS_PUBLISH_AWS_SECRET_ACCESS_KEY` | | The key the build server publishes builds with, see [The build server](#the-build-server). Unset, nobody can publish from the game |
| `GOLEM_WEBSITE_ADDRESS`, `GOLEM_WEBSITE_KEY` | | Where the dungeon and event servers get mobs from, see [Golem's website](#golems-website). Unset, they only have the mobs of our plugins |
| `SERVER_MEMORY` | `3Gi` | Memory limit of each Paper server |
| `SERVER_MEMORY_REQUEST` | `2200Mi` | Memory the scheduler sets aside for each Paper server |
| `NODE_MEMORY` | host RAM less 6 GB | Memory of the k3d node, for example `24g`. The node evicts pods when less than 1 GB is free. Applies only when `up.sh` creates the cluster |
| `ROLES` | `spawn resource camp dungeon event build` | The role fleets to run. The others are stopped |
| `BUFFER_MAX` | | The most servers any role's autoscaler may run, for a small machine |
| `PUBLIC_ADDRESS` | `betterpvp.net` | Where players join, as a host or `host:port`. Outdated proxies move their players there instead of disconnecting them, see [Outdated servers](#outdated-servers) |
| `CLUSTER` | `bpvp` | The k3d cluster name |
| `TARGET` | `k3d` | `k3s` for the production cluster, see [NODES.md](NODES.md) |
| `OBSERVABILITY` | `1` | `0` to leave out Prometheus, Grafana, Loki, Alloy and Headlamp, which take about 2 GB |
| `ALERTS_WEBHOOK` | | The address of a Discord webhook, which turns on [alerts](#alerts). Given but empty turns them off |
| `POSTGRES` | `cluster` | `managed` to use a managed Postgres instead of the one in the cluster, see below |
| `ROLLOUT` | `instant` | `approved` for production: a roll-out waits for someone to press Sync in Argo CD, see below |

`up.sh` turns the logins into Kubernetes secrets. Nothing secret is in this folder.

## On your own PC

`deploy/local.sh` runs a light version of the network in a k3d cluster, without Argo CD. [Tilt](https://tilt.dev) applies `deploy/network` there with `deploy/local/values.yaml` over its values. It needs `tilt` next to the tools above except Python, and Docker with 12 GB or more. On Windows, run it in Git Bash.

```bash
GHCR_USER=<github user> GHCR_TOKEN=<token with read:packages> deploy/local.sh up   # later runs need no login
deploy/local.sh down
```

Players join at `localhost:25565`, which is the only port open to other machines. Tilt's page at `http://localhost:10360` has a row for each role, with its server's log and buttons to start and stop one. The log of `running` lists the servers as they start, fill and stop.

- Servers start when Placement needs one and stop after 5 minutes without players or open camps (`deploy/local/idle.yaml`). When another server has no memory to start, the one that has been empty longest stops after 30 seconds instead. Players who join wait on the loading screen until it has started, and those who travel wait where they are.
- It runs the images rolled out last. `deploy/local.sh use <commit>` runs those of another commit, and `use ci` goes back.
- `deploy/local.sh push <role>` tries uncommitted plugin changes on one role, `swap <role>` changes classes in the server a push started, and `reset <role>` goes back to the image. They work from any checkout, see [One role from your checkout](#one-role-from-your-checkout).
- `up` reads the `ASSETS_` logins of the table above. Without them, servers start without worlds, structures and models.
- The database stays through `down` and through a forced update or a disabled resource on Tilt's page. `k3d cluster delete bpvp-local` removes everything.
- When memory runs out, a server or the monitoring stops and the database keeps running (`postgresMemory` in `deploy/local/values.yaml`).
- `NODE_MEMORY` is the most memory the cluster may use. The first `up` sets it, to what Docker has less 1 GB, and at most 14 GB.
- A role has one server at a time. Once that is full, nobody else gets in until it stops.
- `deploy/local.sh times <role>` shows how long its newest server took to start, for Paper and each plugin, and keeps it in `deploy/local/start-times.tsv`.

Tilt's page also has a row for each of these pages, which listen on `127.0.0.1`:

| Page | Port | Login |
|---|---|---|
| Files | 4477 | None |
| Grafana | 3300 | `KUBECONFIG=$(k3d kubeconfig write bpvp-local) deploy/logins.sh` prints it |
| Headlamp | 4466 | The same |

Grafana and Headlamp come with the rest of the monitoring, which takes about 2 GB. The button on the row `monitoring` or `deploy/local.sh monitoring on` turns it on, and `off` stops it and keeps its history.

To open them from another device on Tailscale, serve them inside the tailnet. This stays on through a reboot, and `tailscale serve --http=<port> off` ends it:

```bash
tailscale serve --bg --http=3300 3300
tailscale serve --bg --http=4466 4466
```

Do that for the files page (`4477`) and Tilt's page (`10360`) only when the tailnet's access rules let nobody else reach this PC on those ports. They have no login, and they can read and change everything in the cluster. A PC that is shared with another tailnet is open to that one on every port, unless a rule limits `autogroup:shared`.

For everything else, such as reading a server's warnings or typing in its console, run `deploy/local.sh` without a command.

## Rollouts

Argo CD follows `camps/main` and syncs these Applications:

| Application | What it is |
|---|---|
| `platform` | Made by `up.sh`. Renders `deploy/platform` into the Applications below |
| `argocd` | Argo CD itself, with `values/argocd.yaml` |
| `agones`, `shulker`, `nats`, `cnpg` | Their charts, with `values/` |
| `monitoring`, `loki`, `alloy`, `headlamp` | Observability, with `values/` |
| `longhorn`, `metallb` | Only with `TARGET=k3s` |
| `network` | `deploy/network`: proxies, servers, fleets, services and dashboards |

Chart versions are in `deploy/platform/values.yaml` and their settings in `values/`. Argo CD looks for new commits every minute.

After a push to `camps/main`, the `Server image` and `Service images` workflows build every image tagged with the commit. Pull requests only run the tests. Nothing rolls out on a push. Run the `Roll out the network` action in GitHub Actions to roll the box out. It writes the newest commit on its branch, `camps/main` unless you give another, whose images are all pushed into `deploy/network/image.yaml` and pushes that, and Argo CD rolls the new images out once. Give it a commit to roll out an older one instead. A change to `deploy/` alone rolls out at once with the images already running.

### Outdated servers

A sync that changes a role's server template gives its Fleet a new GameServerSet. Agones replaces the Ready servers of the older set and leaves the Allocated ones. Placement checks every 10 seconds, and once the new set has a server up, it gives the older servers nothing new and tells each one over NATS that it is outdated (`server.outdated` in `RolloutMessages`).

Agones counts the older Allocated servers against the fleet, so a fleet they fill, such as `resource` at exactly 1 or a role at its `BUFFER_MAX`, would never start a new one. Placement then lets that fleet run one server more until the older ones have stopped: it raises the autoscaler's most, or the fleet's replicas when it has no autoscaler, and keeps the value it raised from in the `betterpvp.net/surge-from` annotation. Argo CD ignores an autoscaler's most, and `fleet-sync` sets it back from `fleets` and `BUFFER_MAX` on every sync.

Proxies are replaced the same way. Shulker marks a proxy Allocated while players are on it, so Placement tells outdated proxies to close one at a time, and only once a current proxy is up. When old proxies fill the fleet, Placement adds one to the `ProxyFleet`'s replicas instead, and `fleet-sync` sets them back to `proxyReplicas`. A closing proxy turns away new connections and takes itself out of the load balancer, by creating Shulker's drain lock so its readiness probe fails. Velocity cannot move a connection to another proxy, so once the load balancer has let go, which takes about 35 seconds, the proxy sends each 1.20.5+ player a transfer packet to `PUBLIC_ADDRESS`. Players are told in chat when the wait starts, then at 1 minute, 30 seconds and 10 seconds. With `ROLLOUT=approved` the wait is 2 minutes, otherwise about 35 seconds. Their client reconnects through a current proxy behind a loading screen, Placement puts them back where they belong, and the new proxy tells them in chat that they were moved after an update. Older clients, and every player on a box with no `PUBLIC_ADDRESS`, are disconnected with a message to reconnect instead. The proxy stops once everyone has gone, or 10 seconds after moving them.

An outdated server, Ready or Allocated, takes no new players. With `ROLLOUT=approved` it first tells the ones on it that they move in 2 minutes, and again at 1 minute, 30 seconds and 10 seconds. With `ROLLOUT=instant` it moves them at once. Its camps reopen on a new server through the usual handover, players at Spawn or another unowned site go to that site on a server Placement picks, and the server stops. Anyone in no site goes to another server of the same role, or to a resource server from a dungeon or event server. With no such server they go where they would land joining the network. A server stopped by Kubernetes does the same, inside its 3 minute grace. So does `/stop` or `/restart` from staff or the console. Anyone still on a server as it stops is handed to the proxy, which moves them on. A server with nobody on it stops at once. The countdown is `core.agones.drainCountdownSeconds` in Core's config, set from `rollout`.

The old names `auto` and `manual` still work and mean `instant` and `approved`. `up.sh` warns once and stores the new name.

### Instant and approved

`ROLLOUT=instant`, the default, keeps Argo CD syncing the `network` app on its own. Every outdated server and proxy is replaced at once, with no warning. Use it for testing boxes.

`ROLLOUT=approved` turns off automatic sync for the `network` app, for production:

```bash
ROLLOUT=approved TARGET=k3s deploy/up.sh
```

A roll-out then shows the `network` app as OutOfSync in Argo CD, and nothing in the cluster changes. When someone presses Sync, the new images and settings go out, and each outdated server counts down for 2 minutes, moves its players and stops. The other apps keep syncing on their own.

### Rollback

With `ROLLOUT=approved`, open the `network` app in Argo CD, choose History and Rollback, and roll back to an earlier revision. That revision's `image.yaml` brings back its images, and the servers on the newer version drain the same way. The next Sync goes back to the newest commit.

With `ROLLOUT=instant`, Argo CD always follows the newest commit, so run `Roll out the network` with an earlier commit instead, or pin the images with `BPVP_TAG=<commit> deploy/up.sh` until a fix is merged.

### From this checkout

```bash
BPVP_BUILD_LOCAL=1 PLUGIN_DIR=~/Downloads/plugins deploy/up.sh
```

`deploy/build-local.sh` builds the suite, the proxy and every service with Gradle, then their images, and the cluster runs those under a new tag each time. It needs no registry, and one login: `REPO_BRAUW_READ_USER` and `REPO_BRAUW_READ_PASSWORD`, for the private Maven repository that holds our model plugin. `BPVP_TAG=ci` goes back to the images CI pushed.

The manifests still come from git. To try a change to them, push the branch and run `BPVP_REVISION=<branch> deploy/up.sh`, then `BPVP_REVISION=camps/main deploy/up.sh` to go back.

To run a box on one commit as a whole, use `deploy/pin.sh <commit>`. It resolves the full SHA, pins the images and the charts to it, and adds a worktree of that commit beside the checkout (`pin-<sha>`), so its own `deploy/check.sh` checks it while the shared checkout stays where it is. `deploy/pin.sh ci` goes back to CI's images and the revision the box followed before, and removes those worktrees. The commit has to be pushed and built by CI.

### One role from your checkout

`deploy/dev.sh` tries uncommitted plugin changes on one role of a k3d box. It runs on your machine and reaches the box over SSH, as `testbox` unless `BPVP_BOX` names another host.

```bash
deploy/dev.sh push camp     # a new server with your plugins, about 90 seconds
deploy/dev.sh swap camp     # changed classes into that running server, about 15 seconds
deploy/dev.sh status        # what each role runs
deploy/dev.sh reset camp    # back to the jars of the image
```

The first push to a role also sends a few classes that the image build moved to the current API (`docker/server/PrepareJars.java`).

`push` builds the plugin jars, where Gradle skips every module that did not change, and sends only the files that differ from what the role's server runs. It mounts the new jars over the image's in the role's fleet, so that role gets a new server the way a roll-out does and the other servers keep running. Later pushes add to earlier ones until `reset`. When a plugin fails to start, the role goes back to what it ran before, also when the push was interrupted.

`swap` changes every server of the role that runs the last push, without a restart or anyone disconnected. Every push loads the agent in `libs/hotswap-agent`, which redefines the changed classes. The JVM only takes new method bodies and new classes in packages that are already loaded. An added or removed method, field, lambda, or nested or anonymous class is refused with the class's name and changes nothing, and needs a `push`. So does code that already ran, such as a constructor or `enable()`, and any file that is not a class, such as a translation.

On your own PC's network, use `deploy/local.sh push <role>`, `swap <role>`, `reset <role>` and `status` instead. A `push` there stops the role's server first, because there is no memory for two, so its players move elsewhere. Leave Spawn or Resource before you push to it, or a second one may start for you while the first stops. A push works while no server of the role runs, and later starts keep the pushed plugins. `reset` starts no server.

- Needs Java 25 on both machines and `private/` checked out for the private jars.
- It leaves out services, the proxy, third-party plugins and `docker/server`. Those still need an image.
- A new migration is refused, because every role shares the database and `reset` does not take it back. `ALLOW_MIGRATIONS=1` pushes it anyway.
- Any sync of the `network` app, such as a pin or a roll-out, also puts the role back on its image. On your own PC that is `deploy/local.sh use`, turning the monitoring on or off, and any edit that changes what `deploy/network` renders.
- It refuses to run on anything but a k3d cluster. Merges still go through CI.

### Managed Postgres

`POSTGRES=managed` points every service and server at a managed Postgres, and the cluster runs no Postgres of its own. On DigitalOcean:

1. Create the databases `betterpvp` and `ledger` and a user for the network. For the build server, also create the database `luckperms` with a user of its own.
2. Add a connection pool for each database in Transaction mode, named after the database and using that user.
3. Add the cluster's nodes to the database's trusted sources.
4. Put the pools' host, port, user and password in the `postgres-managed` secret. Both pools share the host and port.

```bash
kubectl create namespace bpvp
read -rs DB_PASSWORD
kubectl -n bpvp create secret generic postgres-managed --from-literal=host=<pool host> --from-literal=port=<pool port> \
  --from-literal=username=<user> --from-literal=password="$DB_PASSWORD"
POSTGRES=managed deploy/up.sh
```

LuckPerms listens for changes, which a pool in Transaction mode can't pass on, so it connects to the database itself:

```bash
read -rs LUCKPERMS_PASSWORD
kubectl -n bpvp create secret generic luckperms --type=kubernetes.io/basic-auth --from-literal=address=<database host>:<port> \
  --from-literal=username=<luckperms user> --from-literal=password="$LUCKPERMS_PASSWORD"
```

Save the passwords with the team's secrets. Every other connection uses `sslmode=require` and `prepareThreshold=0`. Data already in the cluster's Postgres is not copied over.

Everything works through the pool, the migrations included. Published content and resource pack releases reach the servers and proxies as notices on NATS, sent by whichever server holds the release watch, which reads Postgres every few seconds.

- The images are named `bpvp.local/<name>:local`, so they never go to the team's registry. The server image holds paid plugins.
- `PLUGIN_DIR` is only read. Each `plugins.json` jar without a url is found there by its sha256. Jars with a url are downloaded.
- Without one of those jars no server starts, because Core requires PacketEvents. Dungeon servers also need FastAsyncWorldEdit.
- Put the private repository at `private/` for the Dungeons, Events and Store jars. Without them the dungeon and event roles have nothing of their own to run.

## Fleets

| Fleet | Role | Replicas |
|---|---|---|
| `proxy` | Velocity | 2 |
| `spawn` | spawn | 1 ready spare, 1 to 2 |
| `resource` | resource | exactly 1 |
| `camp` | camp | 1 ready spare, up to 100 |
| `dungeon` | dungeon | 1 ready spare, up to 20 |
| `event` | event | 0. Set to 1 when an event is scheduled |
| `build` | build | 0. Placement starts one when a builder types `/server build` |

```bash
kubectl -n bpvp scale fleet event --replicas 1
```

Each role has a Shulker `MinecraftServerFleet` named `<role>-template`, kept at no servers, which Shulker builds the server config from. On every sync of the `network` app, the `fleet-sync` Job copies its Agones Fleet into the role's own Fleet with the counters (`players`, `camp-slots`) from `fleets` in `network/values.yaml`, loose health, a 3 minute stop grace and a console. A new Fleet starts with `replicas` from there, and a running one keeps what its autoscaler, Placement or `kubectl scale` gave it. The server itself runs the script with which Shulker copies those settings. Buffers become FleetAutoscalers. Server settings are in `network/templates/servers.yaml`.

`fleet-sync` also mounts `/var/lib/bpvp-assets` of the node into every server, where servers on that node share the worlds, structures and models they download, see [Shared downloads](../docker/server/README.md#shared-downloads). The `assets-cache` DaemonSet lets servers write to it. It holds one version of each. Deleting the files in it is safe, and the next server downloads what it needs. After deleting the folder itself, run `kubectl -n bpvp rollout restart daemonset assets-cache`.

Servers stay healthy for Agones while Paper runs, so a slow start or a long tick never gets one deleted.

Core reports each server Ready once Paper has started, with its counters and drain. Shulker's server agent is left out, because its earlier Ready undid allocations.

An admin command can be typed into a server's console with `kubectl -n bpvp attach -i <gameserver> -c minecraft-server`.

A joining player goes to their clan's camp, or to a Spawn server if they are in no clan. A player whose server drains or drops is sent wherever Placement picks next, and a player kicked on purpose is disconnected with the kick's reason. Placement having nowhere turns the player away with a message, so a player in no clan cannot join while no Spawn server is Ready.

## Proxies

The `proxy` fleet runs `ghcr.io/betterpvp/proxy`: Velocity with the BetterPvP proxy plugin (`docker/proxy`). The plugin joins the network over NATS and asks Placement which server each joining player lands on. Its config comes from the `BPVP_` variables in `docker/proxy/start.sh`, or a whole `config.toml` mounted at `/config/betterpvp-proxy.toml`.

The proxies send the resource packs once per connection, so they stay loaded across server switches. They read the newest release of `BPVP_PACK_CHANNEL` from the `resource_pack_release` table, or from the pack server's manifest when the table has none. Servers on the network set `core.resourcepack.enabled` to false and send no packs. A single `all` server sends them itself.

Maintenance is shared by every proxy through the NATS bucket `bpvp-maintenance`. While it is on, only names on the staff or allow list can join, and everyone else online is disconnected. Staff run `/maintenance on`, `/maintenance off` and `/maintenance allow <add|remove> <name>`. The staff list is changed from a proxy's console with `/maintenance staff <add|remove> <name>`, or by writing the key `staff.<lowercase name>` into the bucket. `/maintenance` alone shows the state and both lists.

### Server list

The MOTD is set in `network/templates/proxies.yaml`, as `BPVP_MOTD` and `BPVP_MAINTENANCE_MOTD` in MiniMessage. The server list shows no icon. To change the MOTD, edit those values and merge into `camps/main`. Argo CD applies the new ProxyFleet within a minute and Shulker replaces the proxies, which read the new values at start.

## Services

Each runs one Deployment in `bpvp`, from `network/templates/services/<name>.yaml`. The `Service images` workflow pushes `ghcr.io/betterpvp/<name>` for each one on the branch.

| Service | What it needs here |
|---|---|
| `placement-service` | Placement, on NATS. `network/files/placement-service.toml` is its config. Its service account may list GameServers and create GameServerAllocations in `bpvp` |
| `clans-service` | One replica, so clan changes stay in order. NATS and the `betterpvp` database |
| `ledger-service` | NATS and its own `ledger` database |
| `sessions-service` | NATS |

Every server tells Placement its heap after GC and its milliseconds per tick every 5 seconds. A server past the soft limits in the `[full]` part of Placement's config gets no new players or camps, and past the hard limits it takes no players at all. When every server of a role is full, Placement allocates a spare and Agones starts another.

The heap after GC only drops when Java collects, which an idle server would do too rarely. `-XX:G1PeriodicGCInterval` in `network/templates/servers.yaml` makes a server collect after 30 seconds without a collection, so garbage from its start stops counting within a few minutes. While nobody is on a server, Core has Java keep little free heap, so these collections also give memory back to the machine.

The first world a server opens in the format of an older Minecraft version loads the game's data converter, which holds about 100 MB until the server stops. Publish maps in the format of the version the servers run, `level.dat` included.

Every service and server uses the NATS prefix `bpvp`. Change it in all of them at once.


A new service: add `network/templates/services/<name>.yaml` inside `{{- if has "<name>" .Values.services }}` with `{{ include "network.image" (list . "<name>") }}` as its image. Add it to `services` in `network/values.yaml`, to the `Service images` workflow's list and to `.github/scripts/roll-out.sh`.

Paper servers run on nodes labelled `betterpvp.net/game=true` and everything else on nodes labelled `betterpvp.net/core=true`. `up.sh` gives a local node both labels unless it has one already.

Each server's name (`core.info.server`) is its GameServer's name, which Placement sends camps to. Every server shares the `network` realm (`core.info.realm`), so clans, stats and achievements load for the whole network by season. Placement's `realm` names the same realm, because a joining player's clan is looked up there.

## Observability

Everything here runs in the `monitoring` namespace unless `OBSERVABILITY=0`. Metrics and logs are kept for 7 days, each on a 20 GB volume that outlives its pod. Past 16 GB, Prometheus drops its oldest metrics sooner.

Every Paper server serves its metrics on port 9464 (`core.metrics.enabled` and `core.metrics.port`), and every service on `METRICS_PORT` (9464). Prometheus finds them through the PodMonitors in `network/templates/monitoring/podmonitors.yaml`. Alloy sends every pod's log to Loki.

| Metric | What it is |
|---|---|
| `bpvp_server_players` | Players online |
| `bpvp_server_mspt` | Average milliseconds per tick over the last 100 ticks |
| `bpvp_server_tps` | Ticks per second over the last minute |
| `bpvp_server_heap_post_gc_bytes` | Heap still in use after each pool's last collection |
| `jvm_*`, `process_*` | Memory, GC, threads and CPU of every server and service |
| `nats_*` | Messages, bytes, drops and reconnects of each service's NATS connection |

Server metrics carry `server` (the label, such as `camp-1`) and `role`. Service metrics carry `service`.

Grafana has the dashboard `BetterPvP network` from `network/files/dashboards`. A new dashboard JSON in that folder rolls out like any other change. Headlamp shows the whole cluster.

`OBSERVABILITY=0 deploy/up.sh` removes it all from a running cluster except the two volumes. `kubectl -n monitoring delete pvc --all` deletes those with their history.

### Alerts

Alerts go to a Discord channel through a webhook, and are off until a box has one. In Discord, open the channel's settings, then Integrations, Webhooks, New Webhook and Copy Webhook URL. Then run this once for the box:

```bash
ALERTS_WEBHOOK=<webhook url> deploy/up.sh
```

`up.sh` keeps the address in the secret `monitoring/alerts-webhook`. Whoever has it can post in the channel, so save it with the team's secrets and never put it in git. `ALERTS_WEBHOOK= deploy/up.sh` turns alerts off again and deletes the secret. Leave them off on a box where servers are stopped by hand.

| Alert | Sent when |
|---|---|
| Server not answering | A server runs but its metrics have not answered for 5 minutes |
| No server up | A role or the proxies should have a server and have had none for 5 minutes |
| Server crashed | A server exited or hung without saying that it stops |
| Service down | One of our services has been down for 5 minutes |
| Server slow | A server needs more than 50 ms per tick for 5 minutes, which is under 20 ticks per second |
| Server low on memory | More than 85% of a server's heap is still in use after garbage collection, for 10 minutes |

A server that drains and stops, a role scaled to zero and a roll-out send nothing. Deleting a server's pod by hand, or draining its node, counts as a crash. A message is repeated every 4 hours while the problem lasts, and another says when it is over. The rules are in `values/alerts.yaml`.

They run inside the cluster, so nothing is sent when the whole cluster or its network is down.

## Web UIs

On a box where `up.sh` ran as root, systemd keeps four port forwards on the box's `127.0.0.1`. Each starts again when its pod moves or the box reboots.

| UI | Port | Unit |
|---|---|---|
| Argo CD | 8080 | `bpvp-forward@argocd` |
| Grafana | 3300 | `bpvp-forward@grafana` |
| Headlamp | 4466 | `bpvp-forward@headlamp` |
| Files | 4477 | `bpvp-forward@files` |

`ARGOCD_PORT`, `GRAFANA_PORT`, `HEADLAMP_PORT` and `FILES_PORT` change the ports.

### Over NetBird

When the box is on NetBird, Argo CD, Grafana and Headlamp also listen on its NetBird address, on the same ports. From a NetBird peer, open `http://<box's NetBird name or address>:8080`, `:3300` and `:4466`, with no SSH. NetBird's access policies decide which peers get in, so give the box a group and allow only staff to reach it on those ports. They listen only on that address, never on the box's public one.

The files page has no login, so it stays on `127.0.0.1` and needs SSH.

The forwards use the interface `wt0`, NetBird's default. `NETBIRD_INTERFACE` names another, and `NETBIRD_INTERFACE=` keeps them on `127.0.0.1`. A forward started before NetBird connected, such as at boot, starts again once the interface has an address, and again whenever that address changes.

### Over SSH

One SSH connection opens all four on your machine:

```bash
ssh -N -L 8080:127.0.0.1:8080 -L 3300:127.0.0.1:3300 -L 4466:127.0.0.1:4466 -L 4477:127.0.0.1:4477 root@<box>
```

Or put this in `~/.ssh/config` and run `ssh -N bpvp-uis`:

```
Host bpvp-uis
  HostName <box>
  User root
  LocalForward 8080 127.0.0.1:8080
  LocalForward 3300 127.0.0.1:3300
  LocalForward 4466 127.0.0.1:4466
  LocalForward 4477 127.0.0.1:4477
```

Then open `localhost:8080`, `localhost:3300`, `localhost:4466` and `localhost:4477`.

### Logins

`deploy/logins.sh` on the box prints every login, and the box's NetBird address:

| UI | Login |
|---|---|
| Argo CD | `admin`, with the password in the secret `argocd/argocd-initial-admin-secret` |
| Grafana | `admin`, with the password in the secret `monitoring/grafana-admin` |
| Headlamp | The token in the secret `monitoring/headlamp-token`, which does not expire |
| Files | None. It listens on its pod's 127.0.0.1, so a port-forward, which takes cluster credentials, is the only way in |

Without the forwards, such as on your own machine:

```bash
kubectl -n argocd port-forward svc/argocd-server 8080:80
kubectl -n monitoring port-forward svc/monitoring-grafana 3300:80
kubectl -n monitoring port-forward svc/headlamp 4466:80
kubectl -n bpvp port-forward svc/files-service 4477:80
```

The files page (`files-service`) lists the pods in `bpvp`. Pick a container to browse its files: download a file, the last 256 KB of a log (`tail`) or a folder as a `.tar.gz`, or upload a file into the open folder. An upload never replaces a file that is there. A pod's files go with it, so download a saved Polar world or a crash report before its server is replaced. It reads and writes through `kubectl exec`, with `find`, `stat`, `cat`, `tail`, `tar` and `dd`, which a container without them can't be browsed with.

Players and staff see a short label instead, such as `camp-1`. A server claims the lowest free label for its role from the `bpvp-labels` bucket at startup, frees it on shutdown, and a crashed server's label frees itself 30 seconds later. The label is on the GameServer as `agones.dev/sdk-label` and `/whereami` shows it with the GameServer name.

Staff (Helper and up) move with `/server <label or GameServer name>`. Placement allocates the target first, so a Ready server becomes Allocated and is never scaled down under them. The proxy removes Velocity's own `/server`, which would skip Placement.

```bash
kubectl -n bpvp get gameservers -L agones.dev/sdk-label
```

## The build server

Builders work on a server of role `build`, see [docs/systems/build-server.md](../docs/systems/build-server.md). LuckPerms on the proxies and on that server decides who gets in, and Core ranks count for nothing there. It has its own database, `luckperms`, and `up.sh` makes its login in the `luckperms` secret.

A proxy installs LuckPerms when it starts, and only when the secret is there and the database answers. So on a box from before the secret, and on a new box once Postgres is up, run `up.sh` and then restart the proxies. That disconnects their players:

```bash
kubectl -n bpvp delete pods -l app.kubernetes.io/component=proxy
```

Until then nobody can use the build server, and everything else works as usual.

Set the groups up once, in the console of a build server, since a proxy's console takes no input:

```bash
kubectl -n bpvp scale fleet build --replicas 1
kubectl -n bpvp get gameservers -l betterpvp.net/role=build
kubectl -n bpvp attach -i <server> -c minecraft-server   # Ctrl+C leaves the server running
```

```
lp creategroup builder
lp group builder permission set betterpvp.build.join true
lp group builder permission set worldedit.* true
lp group builder permission set fawe.bypass true
lp group builder permission set voxelsniper.* true
lp creategroup leadbuilder
lp group leadbuilder parent add builder
lp group leadbuilder permission set betterpvp.build.publish true
lp creategroup administrator
lp group administrator parent add leadbuilder
lp group administrator permission set betterpvp.build.send true
```

`lp user <name> parent add builder` then lets someone build. It counts at once on every proxy and on the build server. Finish with `kubectl -n bpvp scale fleet build --replicas 0`.

Builds are kept in a restic repository of their own, apart from the published assets. `BUILD_STORE_REPOSITORY` can point beside them in the same bucket, such as `s3:s3.us-east-2.amazonaws.com/<assets bucket>/builds`. Give it an AWS key of its own that can list the bucket and read, write and delete under `builds/` only, so a build server can't change what is published. Make the password with `openssl rand -base64 32` and save it with the team's secrets, since nobody can read the builds without it. The build server makes the repository itself the first time.

`betterpvp.build.publish` lets lead builders publish builds and delete uploads. Publishing adds versions to the build assets, which takes an AWS key of its own in `ASSETS_PUBLISH_AWS_*`, together with the read-only `ASSETS_*` ones. Only the build server gets it. The key needs these actions, on the bucket itself or on the paths in it:

| Action | On |
|---|---|
| `s3:GetBucketLocation`, `s3:ListBucket` | the bucket |
| `s3:GetObject`, `s3:PutObject` | `assets/*` |
| `s3:DeleteObject` | `assets/locks/*` |

It can't delete a published version that way, but whoever has it can overwrite one, so turn on versioning for the bucket. What is published reaches every cluster that reads the same bucket, when its servers start again. Servers whose image pins the build assets need a new image first.

## Golem's website

Mobs are made on Golem's website, which runs apart from the network, see `deploy` in Golem's repository. The dungeon and event servers get the mobs of our network there when they start, and each change within seconds after that. A server that can't reach it goes on with what it got last.

Someone who can open our network there makes a key on its page, under **Servers and keys**. Then run this once for the box:

```bash
GOLEM_WEBSITE_ADDRESS=https://<the website> GOLEM_WEBSITE_KEY=golem_<the rest> deploy/up.sh
```

`up.sh` keeps both in the secret `golem-website`, and servers that start after that use them. Whoever has the key can read all mobs of the network and send others, so save it with the team's secrets and never put it in git. Removing the key on that page cuts off the servers at once.

A server tells the website its role as its group. On a website with Golem 0.7.0 or newer, the owner of our network sets what each group gets, by the tags of mobs. Without rules every server gets all mobs.

## Look around

```bash
kubectl -n bpvp get fleets,gameservers
kubectl -n bpvp logs <gameserver pod> -c minecraft-server -f
kubectl -n bpvp exec -it postgres-1 -- psql betterpvp
```

## Check

```bash
deploy/check.sh        # every fleet in ROLES is Ready, the services run, Placement sends a new player to a Spawn server every proxy knows, localhost:25565 answers
deploy/down.sh
deploy/check.sh down   # nothing is left
```

The check asks Placement where a new player goes, the way a joining proxy does. Joining with a Minecraft client is checked by hand.

`check.sh` also fails when Core or another BetterPvP plugin did not start on a server, since Shulker reports a server Ready either way.

`deploy/network-check.sh` checks the network by machine, one step at a time:

```bash
deploy/network-check.sh event       # event scales from 0 to 1 and back
deploy/network-check.sh placement   # Placement fills one camp server, then allocates a second
deploy/network-check.sh drain       # the first camp server, deleted, reports no room, stops in its grace and gets no new camps
deploy/network-check.sh handover    # a camp opened from the console counts, is saved when its server drains and reopens on another
deploy/network-check.sh rollout bpvp.local/server:local-2   # after BPVP_BUILD_LOCAL=1 BPVP_TAG=local-2 up.sh, every server runs it, Allocated ones too
```

Run `placement`, `drain` and `handover` in that order, one at a time, on a `camp` fleet allowed two servers.

`handover` opens a camp with `site create camp <owner>` on a server's console (`kubectl attach -i`). Without build assets there is no camp template, so it copies the server's own world as one.

On a machine with 8 GB for Docker, run the roles in batches with `BUFFER_MAX` so the spares fit:

```bash
BPVP_BUILD_LOCAL=1 PLUGIN_DIR=~/Downloads/plugins ROLES="spawn resource" BUFFER_MAX=1 deploy/up.sh && ROLES="spawn resource" deploy/check.sh
BPVP_BUILD_LOCAL=1 BPVP_SKIP_BUILD=1 ROLES="dungeon event" BUFFER_MAX=1 deploy/up.sh && deploy/network-check.sh event
BPVP_BUILD_LOCAL=1 BPVP_SKIP_BUILD=1 ROLES=camp BUFFER_MAX=2 deploy/up.sh && deploy/network-check.sh placement && deploy/network-check.sh drain && deploy/network-check.sh handover
```

## Down

```bash
deploy/down.sh
```

It deletes the cluster with its volumes and the Postgres data.
