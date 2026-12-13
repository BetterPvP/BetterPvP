# Network

How the network on `camps/main` fits together. Setup and operations are in `deploy/README.md` (a local box) and `deploy/NODES.md` (production) on that branch. The diagrams are exported from [BetterPvP-network-architecture.drawio](BetterPvP-network-architecture.drawio). After editing it in draw.io, export each page to `images/` again.

## Runtime

![Runtime: proxies, Paper fleets, NATS, services, Postgres and Agones](images/network-runtime.png)

The proxies, the Paper servers and the services only talk to each other over NATS. The direct links are Placement to the Agones API, `files-service` to the Kubernetes API, and the servers, `clans-service` and `ledger-service` to Postgres. Everything except the Paper servers runs on core nodes, in the `bpvp` namespace.

## A player joining

1. The player connects through the load balancer to one of the proxies. While maintenance is on (the `bpvp-maintenance` bucket), only names on the staff or allow list get in.
2. The proxy asks Placement over NATS where the player goes. Servers past their heap or tick limits get no new players.
3. When every server of the role is full, Placement allocates a spare through Agones and the autoscaler starts another.
4. Placement answers with the player's clan camp, or a Spawn server if they're in no clan.
5. The proxy connects the player to that server.
6. The server claims the player's lease, so only one server saves their data at a time.
7. `sessions-service` grants it once no other server holds it. A lease lasts past the server's last heartbeat, so a server that stops answering loses its players. A lease the server's heartbeats stop listing is dropped after 90 seconds, in case its release was lost.

When a player's server drains or drops, the proxy asks Placement again and moves them. If Placement has nowhere to put them, the player is turned away with a message.

## How a merge rolls out

![Rollout: merge, CI, the Roll out action, Argo CD, then Placement drains outdated servers](images/network-rollout.png)

Images build on every push, but nothing reaches the network until someone runs the Roll out action. A change to `deploy/` alone rolls out as soon as it is merged, using the images already running. Proxies are replaced one at a time, and their players reconnect through the load balancer.

## Fleets

| Fleet | Servers | Players each |
|---|---|---|
| `proxy` | 2 Velocity | |
| `spawn` | 1 ready spare, 1 to 2 | 200 |
| `resource` | exactly 1 | 500 |
| `camp` | 1 ready spare, up to 100, 6 camps each | 200 |
| `dungeon` | 1 ready spare, up to 20 | 100 |
| `event` | 0, scaled to 1 when an event is scheduled | 200 |

The numbers come from `fleets` in `deploy/network/values.yaml`.

## Services

| Service | What it does | Stores |
|---|---|---|
| `placement-service` | Picks the server for each join and camp, allocates spares through Agones, and announces outdated servers during a rollout | NATS key-value |
| `sessions-service` | Keeps the lease on which server owns each player, and which proxy each account is on. Only the instance holding the `<prefix>-sessions-owner` key answers, and rollouts replace the pod instead of overlapping two | in memory, rebuilt from heartbeats |
| `clans-service` | Applies clan changes one at a time and announces each one. Runs as a single replica to keep that order | `betterpvp` database |
| `ledger-service` | Keeps balances and postings. Each call is all or nothing | `ledger` database |
| `files-service` | A web page to browse, download and upload files in any running pod, such as a log or a world saved in game. It runs commands in the pod through the Kubernetes API, and listens only on its own 127.0.0.1, so only a port-forward reaches it | nothing |

## Shared state on NATS

| Bucket | What it holds |
|---|---|
| `bpvp-maintenance` | Whether maintenance is on, plus the staff and allow lists. Every proxy reads it |
| `bpvp-labels` | Short server labels such as `camp-1`. A crashed server's label frees itself after 30 seconds |

## Nodes

| Kind | Label | Runs |
|---|---|---|
| `core` | `betterpvp.net/core=true` | Agones, Shulker and its Redis, NATS, Postgres, the services, the proxies, Longhorn volumes and observability |
| `game` | `betterpvp.net/game=true` | Paper servers, about 2.5 GB each, on ports 7000 to 8000 |
| `all` | both | Everything, for a small cluster or a local k3d box |

Prometheus scrapes port 9464 on every server and service, and Alloy sends every pod's log to Loki. Grafana and Headlamp run alongside them in the `monitoring` namespace. The web pages, including the files page on port 4477, are reached through port-forwards, as `deploy/README.md` (Web UIs) describes.
