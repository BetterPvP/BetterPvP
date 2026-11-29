# Production cluster

Production runs on k3s across several machines. `deploy/k3s/node.sh` turns a machine into a node and `TARGET=k3s deploy/up.sh` installs Argo CD on the cluster, which installs the network.

Every node is one of these kinds:

| Kind | Label | Runs |
|---|---|---|
| `core` | `betterpvp.net/core=true` | Agones, Shulker, NATS, Postgres, the services, the proxies, Longhorn volumes, Prometheus, Grafana, Loki and Headlamp |
| `game` | `betterpvp.net/game=true` | Paper servers |
| `all` | both | everything, for a small cluster |

The cluster needs at least one core node and one game node, or one `all` node.

## Machines

- Rocky Linux, Alma, RHEL, Debian or Ubuntu, with root.
- Every node reaches every other node. A private network between them is best.
- Core nodes need 4 GB or more. Game nodes need about 2.5 GB for each Paper server they hold.

## Ports

`node.sh` opens these in firewalld or ufw when one is running. Open the same ones in the provider's firewall.

| Port | From | Nodes |
|---|---|---|
| 6443/tcp | other nodes and your machine | control plane |
| 2379-2380/tcp | other control plane nodes | control plane |
| 10250/tcp | other nodes | all |
| 51820/udp | other nodes | all |
| 7000-8000/tcp and udp | other nodes | game |
| 7946/tcp and udp | other core nodes | core |
| 25565/tcp | players | core |
| 30000-32767/tcp | the provider's load balancer | core, with `CLOUD_PROVIDER=external` |

7000-8000 is the Agones port range in `values/nodes/agones.yaml`. Change both together with `GAME_PORTS`.

## First machine

```bash
curl -sfL https://raw.githubusercontent.com/BetterPvP/BetterPvP/network/preview/deploy/k3s/node.sh | sudo bash -s -- init
```

It installs k3s as the control plane on a core node and prints the cluster token and the command that adds a node. Save the token with the team's secrets.

Copy `/etc/rancher/k3s/k3s.yaml` from the machine to `~/.kube/config` on yours and replace `127.0.0.1` in it with the machine's address.

## Add a node

On the new machine:

```bash
curl -sfL https://raw.githubusercontent.com/BetterPvP/BetterPvP/network/preview/deploy/k3s/node.sh | sudo bash -s -- join game https://<first machine>:6443 <token>
```

Use `core`, `game` or `all` for its kind. The node joins with its label and the cluster starts using it. Game nodes take new Paper servers right away. Core nodes take new pods, and Longhorn copies volumes onto them over time.

Add `--control-plane` to a core or `all` node to make it a control plane node too. Run three control plane nodes so the cluster survives losing one.

Check it joined:

```bash
kubectl get nodes -L betterpvp.net/core,betterpvp.net/game
```

### Settings

Set these before `sudo` on the command, for example `curl ... | sudo NODE_IP=10.0.0.5 bash -s -- join game ...`.

| Variable | Default | What it is |
|---|---|---|
| `NODE_IP` | k3s picks one | The address other nodes reach this one on, such as its private network address |
| `TRUSTED_SOURCES` | | Comma separated addresses or ranges of the other nodes. Set, the ports between nodes only accept them. Include your own address for 6443 |
| `CLOUD_PROVIDER` | | `external` when the provider's cloud controller runs in the cluster |
| `GAME_PORTS` | `7000-8000` | The Agones port range |
| `K3S_VERSION` | `v1.34.13+k3s1` | The k3s version. Every node runs the same one |

Every control plane node needs the same `CLOUD_PROVIDER`.

## Install the network

From your machine, with the kubeconfig above:

```bash
TARGET=k3s ROLLOUT=approved METALLB_ADDRESSES=<address> GHCR_USER=<github user> GHCR_TOKEN=<token> deploy/up.sh
TARGET=k3s deploy/check.sh
```

Argo CD installs Longhorn and the load balancer, then everything it installs locally. The variables in `deploy/README.md` work the same, except `BPVP_BUILD_LOCAL`. The port forwards are only set up when `up.sh` runs as root on a machine with systemd, so from your machine use `kubectl port-forward` as in [README.md](README.md#web-uis).

With `ROLLOUT=approved` a roll-out waits until staff press Sync on the `network` app in Argo CD, see [Rollouts](README.md#rollouts).

| Variable | Default | What it is |
|---|---|---|
| `TARGET` | `k3d` | `k3s` for this cluster. kubectl's current context is used |
| `LOAD_BALANCER` | `metallb` | `metallb`, or `provider` for the provider's load balancer |
| `METALLB_ADDRESSES` | | With `metallb`, the addresses players join on, comma separated, such as a core node's public address or a failover address routed to the core nodes |
| `STORAGE_REPLICAS` | `2` | How many core nodes hold a copy of each volume |
| `POSTGRES` | `cluster` | `managed` for a managed Postgres, set up as in [README.md](README.md#managed-postgres) |

With `LOAD_BALANCER=provider`, install the provider's cloud controller first and join every node with `CLOUD_PROVIDER=external`.

Players join on the proxies' address:

```bash
kubectl -n bpvp get services -l app.kubernetes.io/component=proxy
```

## Storage

Longhorn keeps every volume on `STORAGE_REPLICAS` core nodes, so NATS and Postgres move to another core node when theirs goes away. NATS runs three servers spread over the core nodes and keeps each stream on all three. Shulker's Redis keeps nothing on disk.

Longhorn needs iSCSI on core nodes, which `node.sh` installs. On Ubuntu, if `multipathd` runs, add `blacklist { devnode "^sd[a-z0-9]+" }` to `/etc/multipath.conf` and restart it.

## Remove a node

```bash
kubectl drain <node> --ignore-daemonsets --delete-emptydir-data
kubectl delete node <node>
```

Draining a game node stops its Paper servers in their grace period and Agones starts new ones on the other game nodes. On the machine, run `/usr/local/bin/k3s-agent-uninstall.sh`, or `/usr/local/bin/k3s-uninstall.sh` on a control plane node.

Remove a core node only while another core node holds a copy of its volumes. Longhorn shows this under Volumes:

```bash
kubectl -n longhorn-system port-forward service/longhorn-frontend 8000:80
```
