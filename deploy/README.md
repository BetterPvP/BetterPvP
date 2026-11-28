# Local cluster

Production runs on k3s across several machines, see [NODES.md](NODES.md).

One command runs the whole network on your machine in a k3d cluster:

| Piece | Version |
|---|---|
| k3s | v1.34.13-k3s1 |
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

Docker, `k3d`, `kubectl`, `helm` 4.1.3 or newer, `git`, `jq`, and Python for `check.sh`.

Each Paper server uses about 2.2 GB, and the rest of the cluster about 2 GB. Every role at once needs Docker to have 12 GB or more. With less, start a few roles at a time with `ROLES`:

```bash
ROLES="spawn resource" deploy/up.sh
ROLES="camp dungeon event" deploy/up.sh   # stops spawn and resource
```

## Up

```bash
GHCR_USER=<github user> GHCR_TOKEN=<token with read:packages> deploy/up.sh
```

It creates the cluster `bpvp`, installs everything and starts the fleets. Run it again to upgrade in place. Servers take a few minutes to start, then join at `localhost:25565`.

| Variable | Default | What it is |
|---|---|---|
| `BPVP_TAG` | `network-preview` | The tag of every image. Any tag CI pushed, such as a commit |
| `BPVP_IMAGE` | `ghcr.io/betterpvp/server:$BPVP_TAG` | The server image, when it differs |
| `SERVICES` | `placement-service clans-service ledger-service sessions-service` | The services to run |
| `SERVICE_TAG` | `$BPVP_TAG` | The service and proxy images' tag, when it differs |
| `BPVP_PROXY_IMAGE` | `ghcr.io/betterpvp/proxy:$SERVICE_TAG` | The proxy image, when it differs |
| `BPVP_BUILD_LOCAL` | | `1` to build every image from this checkout first, see below |
| `BPVP_SKIP_BUILD` | | `1` with `BPVP_BUILD_LOCAL` to reuse the images it built last |
| `PLUGIN_DIR` | | With `BPVP_BUILD_LOCAL`, a folder holding the `plugins.json` jars that have no url |
| `BPVP_IMAGE_LOCAL` | | `1` to use images already on this machine instead of pulling them |
| `GHCR_USER`, `GHCR_TOKEN` | | A GitHub login that can read the image. Save the token with the team's secrets |
| `ASSETS_BUCKET`, `ASSETS_AWS_ACCESS_KEY_ID`, `ASSETS_AWS_SECRET_ACCESS_KEY`, `ASSETS_RESTIC_PASSWORD` | | Read-only build assets access. Unset, servers start without assets |
| `SERVER_MEMORY` | `3Gi` | Memory limit of each Paper server |
| `SERVER_MEMORY_REQUEST` | `2200Mi` | Memory the scheduler sets aside for each Paper server |
| `NODE_MEMORY` | host RAM less 6 GB | Memory of the k3d node, for example `24g`. The node evicts pods when less than 1 GB is free. Applies only when up.sh creates the cluster |
| `ROLES` | `spawn resource camp dungeon event` | The role fleets to run. The others are stopped |
| `BUFFER_MAX` | | The most servers any role's autoscaler may run, for a small machine |
| `CLUSTER` | `bpvp` | The k3d cluster name |
| `TARGET` | `k3d` | `k3s` for the production cluster, see [NODES.md](NODES.md) |
| `OBSERVABILITY` | `1` | `0` to leave out Prometheus, Grafana, Loki, Alloy and Headlamp, which take about 2 GB |
| `POSTGRES` | `cluster` | `managed` to use a managed Postgres instead of the one in the cluster, see below |

The script turns these into Kubernetes secrets in the `bpvp` namespace. Nothing secret is in this folder.

### From this checkout

```bash
BPVP_BUILD_LOCAL=1 PLUGIN_DIR=~/Downloads/plugins deploy/up.sh
```

`deploy/build-local.sh` builds the suite, the proxy and every service with Gradle, then their images, and the cluster runs those. It needs no registry and no secrets.

### Managed Postgres

`POSTGRES=managed` points every service and server at a managed Postgres, and the cluster runs no Postgres of its own. On DigitalOcean:

1. Create the databases `betterpvp` and `ledger` and a user for the network.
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

Save the password with the team's secrets. Every connection uses `sslmode=require` and `prepareThreshold=0`. Data already in the cluster's Postgres is not copied over.

Through a transaction pool, a server does not hear published content or resource pack releases until it restarts. Both listen with `LISTEN`, which only a session pool or a direct connection delivers. Everything else, the migrations included, works through the pool.

- The images are named `bpvp.local/<name>:local`, so they never go to the team's registry. The server image holds paid plugins.
- `PLUGIN_DIR` is only read. Each `plugins.json` jar without a url is found there by its sha256. Jars with a url are downloaded.
- Without one of those jars no server starts, because Core requires PacketEvents. Dungeon servers also need FastAsyncWorldEdit and MythicMobs.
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

```bash
kubectl -n bpvp scale fleet event --replicas 1
```

Each role has a Shulker `MinecraftServerFleet` named `<role>-template`, kept at no servers, which Shulker builds the server config from. `up.sh` copies its Agones Fleet into the role's own Fleet with the replicas, buffer and counters (`players`, `camp-slots`) from `manifests/fleets.json`, loose health, a 45 second stop grace and a console. Change replicas and buffers in `fleets.json` and server settings in `manifests/servers.yaml`, then run `up.sh` again.

Servers stay healthy for Agones while Paper runs, so a slow start or a long tick never gets one deleted.

Core reports each server Ready once Paper has started, with its counters and drain. Shulker's server agent is left out, because its earlier Ready undid allocations.

An admin command can be typed into a server's console with `kubectl -n bpvp attach -i <gameserver> -c minecraft-server`.

A joining player goes to their clan's camp, or to a Spawn server if they are in no clan. A player whose server drains or drops is sent wherever Placement picks next, and a player kicked on purpose is disconnected with the kick's reason. Placement having nowhere turns the player away with a message, so a player in no clan cannot join while no Spawn server is Ready.

## Proxies

The `proxy` fleet runs `ghcr.io/betterpvp/proxy`: Velocity with the BetterPvP proxy plugin (`docker/proxy`). The plugin joins the network over NATS and asks Placement which server each joining player lands on. Its config comes from `BPVP_NATS_URL`, `BPVP_NATS_TOKEN`, `BPVP_NATS_PREFIX` and `BPVP_NATS_REPLICAS`, or a whole `config.toml` mounted at `/config/betterpvp-proxy.toml`.

Maintenance is shared by every proxy through the NATS bucket `bpvp-maintenance`. While it is on, only names on the staff or allow list can join, and everyone else online is disconnected. Staff run `/maintenance on`, `/maintenance off` and `/maintenance allow <add|remove> <name>`. The staff list is changed from a proxy's console with `/maintenance staff <add|remove> <name>`, or by writing the key `staff.<lowercase name>` into the bucket. `/maintenance` alone shows the state and both lists.

## Services

Each runs one Deployment in `bpvp`, from `manifests/services/<name>.yaml`. The `Service images` workflow pushes `ghcr.io/betterpvp/<name>` for each one on the branch.

| Service | What it needs here |
|---|---|
| `placement-service` | Placement, on NATS. `manifests/services/placement-service.toml` is its config. Its service account may list GameServers and create GameServerAllocations in `bpvp` |
| `clans-service` | One replica, so clan changes stay in order. NATS and the `betterpvp` database |
| `ledger-service` | NATS and its own `ledger` database |
| `sessions-service` | NATS |

Every server tells Placement its heap after GC and its milliseconds per tick every 5 seconds. A server past the soft limits in the `[full]` part of Placement's config gets no new players or camps, and past the hard limits it takes no players at all. When every server of a role is full, Placement allocates a spare and Agones starts another.

Every service and server uses the NATS prefix `bpvp`. Change it in all of them at once.


A new service: add `manifests/services/<name>.yaml` with `__IMAGE__` and `__PULL_POLICY__` where the image goes, add it to `SERVICES` and to the `Service images` workflow's list.

Paper servers run on nodes labelled `betterpvp.net/game=true` and everything else on nodes labelled `betterpvp.net/core=true`. `up.sh` gives a local node both labels unless it has one already.

Each server's name (`core.info.server`) is its GameServer's name, which Placement sends camps to. Every server shares the `network` realm (`core.info.realm`), so clans, stats and achievements load for the whole network by season. Placement's `realm` names the same realm, because a joining player's clan is looked up there.

## Observability

Everything here runs in the `monitoring` namespace unless `OBSERVABILITY=0`. Metrics are kept for 7 days and logs for 7 days, both only until their pod restarts.

Every Paper server serves its metrics on port 9464 (`core.metrics.enabled` and `core.metrics.port`), and every service on `METRICS_PORT` (9464). Prometheus finds them through the PodMonitors in `manifests/monitoring/podmonitors.yaml`. Alloy sends every pod's log to Loki.

| Metric | What it is |
|---|---|
| `bpvp_server_players` | Players online |
| `bpvp_server_mspt` | Average milliseconds per tick over the last 100 ticks |
| `bpvp_server_tps` | Ticks per second over the last minute |
| `bpvp_server_heap_post_gc_bytes` | Heap still in use after each pool's last collection |
| `jvm_*`, `process_*` | Memory, GC, threads and CPU of every server and service |
| `nats_*` | Messages, bytes, drops and reconnects of each service's NATS connection |

Server metrics carry `server` (the label, such as `camp-1`) and `role`. Service metrics carry `service`.

Grafana has the dashboard `BetterPvP network` from `manifests/monitoring/dashboards`. A new dashboard JSON in that folder is picked up on the next `up.sh`.

```bash
kubectl -n monitoring port-forward svc/monitoring-grafana 3000:80
kubectl -n monitoring get secret grafana-admin -o jsonpath='{.data.admin-password}' | base64 -d
```

Then open `localhost:3000` and sign in as `admin` with that password.

Headlamp shows the whole cluster:

```bash
kubectl -n monitoring port-forward svc/headlamp 4466:80
kubectl -n monitoring create token headlamp
```

Open `localhost:4466` and paste the token.

To remove it all from a running cluster:

```bash
helm -n monitoring uninstall headlamp alloy loki monitoring
```

Players and staff see a short label instead, such as `camp-1`. A server claims the lowest free label for its role from the `bpvp-labels` bucket at startup, frees it on shutdown, and a crashed server's label frees itself 30 seconds later. The label is on the GameServer as `agones.dev/sdk-label` and `/whereami` shows it with the GameServer name.

Staff (Helper and up) move with `/server <label or GameServer name>`. Placement allocates the target first, so a Ready server becomes Allocated and is never scaled down under them. The proxy removes Velocity's own `/server`, which would skip Placement.

```bash
kubectl -n bpvp get gameservers -L agones.dev/sdk-label
```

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
deploy/network-check.sh rollout bpvp.local/server:local-2   # after up.sh with that image, every Ready server runs it
```

Run `placement`, `drain` and `handover` in that order, one at a time, on a `camp` fleet allowed two servers. Allocated servers keep their image until they stop.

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
