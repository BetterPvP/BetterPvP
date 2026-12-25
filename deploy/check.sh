#!/usr/bin/env bash
# Checks the local cluster, or with TARGET=k3s the production cluster kubectl points at.
#   deploy/check.sh        every fleet reaches Ready, every pod runs on its kind of node and the proxies answer
#   deploy/check.sh down   nothing of the cluster is left after deploy/down.sh
set -euo pipefail
CLUSTER=${CLUSTER:-bpvp}
NS=bpvp
TARGET=${TARGET:-k3d}
TIMEOUT=${TIMEOUT:-900}

if [[ ${1:-} == down ]]; then
  left=$(docker ps -a --format '{{.Names}}' | grep -c "^k3d-$CLUSTER-" || true)
  volumes=$(docker volume ls --format '{{.Name}}' | grep -c "^k3d-$CLUSTER-" || true)
  if k3d cluster list "$CLUSTER" >/dev/null 2>&1 || (( left + volumes > 0 )); then
    echo "FAIL: cluster $CLUSTER still has $left containers and $volumes volumes" >&2
    exit 1
  fi
  echo "ok: cluster $CLUSTER is gone"
  exit 0
fi

[[ $TARGET == k3d ]] && kubectl config use-context "k3d-$CLUSTER" >/dev/null

# Ready game servers each fleet needs: the proxies, then a server per role in ROLES. Event and build start at none.
declare -A want=([proxy]=2 [spawn]=1 [resource]=1 [camp]=1 [dungeon]=1 [event]=0 [build]=0)
deadline=$(( $(date +%s) + TIMEOUT ))
for fleet in proxy ${ROLES:-spawn resource camp dungeon event build}; do
  while true; do
    ready=$(kubectl -n "$NS" get fleet "$fleet" -o jsonpath='{.status.readyReplicas}' 2>/dev/null || true)
    allocated=$(kubectl -n "$NS" get fleet "$fleet" -o jsonpath='{.status.allocatedReplicas}' 2>/dev/null || true)
    (( ${ready:-0} + ${allocated:-0} >= want[$fleet] )) && kubectl -n "$NS" get fleet "$fleet" >/dev/null 2>&1 && break
    if (( $(date +%s) > deadline )); then
      kubectl -n "$NS" get fleets,gameservers
      echo "FAIL: fleet $fleet has ${ready:-0} Ready of ${want[$fleet]}" >&2
      exit 1
    fi
    sleep 10
  done
  echo "ok: fleet $fleet has ${ready:-0} Ready and ${allocated:-0} Allocated"
done

# Every GameServer declares the counters core reports.
for gs in $(kubectl -n "$NS" get gameservers -l betterpvp.net/role -o name); do
  counters=$(kubectl -n "$NS" get "$gs" -o jsonpath='{.spec.counters}')
  if [[ $counters != *'"players"'* || $counters != *'"camp-slots"'* ]]; then
    echo "FAIL: $gs does not declare the players and camp-slots counters" >&2
    exit 1
  fi
done
echo "ok: every server declares the players and camp-slots counters"

# A server can be Ready with a BetterPvP plugin broken, so each server's log must show Core running. The build server
# has no Core.
for gs in $(kubectl -n "$NS" get gameservers -l 'betterpvp.net/role,betterpvp.net/role!=build' -o name); do
  log=$(kubectl -n "$NS" logs "${gs#*/}" -c minecraft-server 2>/dev/null || true)
  if grep -E "Error occurred while enabling (Core|Clans|Champions|Shops|Progression|Dungeons|Events|Store) " <<<"$log"; then
    echo "FAIL: a BetterPvP plugin did not start on ${gs#*/}" >&2
    exit 1
  fi
  grep -q "Reporting lifecycle to the Agones sidecar" <<<"$log" || { echo "FAIL: Core is not running on ${gs#*/}" >&2; exit 1; }
done
echo "ok: Core and every BetterPvP plugin started on every server"

# The services run, and Placement may read GameServers and allocate them.
for service in ${SERVICES:-placement-service clans-service ledger-service sessions-service}; do
  if ! kubectl -n "$NS" rollout status "deployment/$service" --timeout=300s >/dev/null; then
    kubectl -n "$NS" logs "deployment/$service" --tail 30 >&2 || true
    echo "FAIL: $service is not running" >&2
    exit 1
  fi
  echo "ok: $service is running"
done
placement=system:serviceaccount:$NS:placement-service
for check in "list gameservers.agones.dev" "create gameserverallocations.allocation.agones.dev"; do
  # shellcheck disable=SC2086
  [[ $(kubectl -n "$NS" auth can-i $check --as="$placement") == yes ]] || { echo "FAIL: Placement cannot $check" >&2; exit 1; }
done
echo "ok: Placement can list GameServers and allocate them"

# Players in no clan join on a Spawn server, so the rest needs one.
[[ " ${ROLES:-spawn} " == *" spawn "* ]] || exit 0

# Every proxy adds a Ready Spawn server to its server directory a few seconds later, so joining players land on one.
for pod in $(kubectl -n "$NS" get pods -l app.kubernetes.io/component=proxy -o name); do
  for _ in $(seq 30); do
    grep -q "Added server 'spawn-" <(kubectl -n "$NS" logs "$pod" -c proxy 2>/dev/null) && continue 2
    sleep 5
  done
  echo "FAIL: $pod has not added a Spawn server" >&2
  exit 1
done
echo "ok: every proxy has a Spawn server to send players to"

# The BetterPvP proxy plugin runs on every proxy and has joined the network.
for pod in $(kubectl -n "$NS" get pods -l app.kubernetes.io/component=proxy -o name); do
  if ! grep -q "joined the network" <(kubectl -n "$NS" logs "$pod" -c proxy 2>/dev/null); then
    echo "FAIL: $pod has no BetterPvP proxy plugin on the network" >&2
    exit 1
  fi
done
echo "ok: every proxy runs the BetterPvP plugin on the network"

# The question a proxy asks Placement when a player joins. A player in no clan is sent to a Spawn server.
player=$(cat /proc/sys/kernel/random/uuid)
request='{"v":1,"topic":"placement.join","origin":"deploy-check","correlationId":"deploy-check","reply":false,"payload":{"player":"'"$player"'","asker":"deploy-check"}}'
# kubectl copies the pod's stdout and stderr as separate streams, so nats' log lines on stderr can land in the
# middle of the reply. Only stdout is parsed, and stderr is kept for the failure message.
errors=$(mktemp)
reply=$(kubectl -n "$NS" run "placement-check-$RANDOM" --rm -i --restart=Never --quiet --image=natsio/nats-box:0.18.1 --command -- nats req -s nats://nats:4222 --timeout 10s bpvp.bus.placement.join "$request" 2>"$errors" || true)
# nats req prints the first reply and exits, so it never prints two. kubectl run --rm -i can print a fast pod's output
# twice, once attached and once from its logs, so identical answers count once. Two different answers would mean two
# Placement instances answered, which only one may (CLANS-183).
answers=$(jq -Rc 'fromjson? | select(type == "object" and (.payload | type) == "object")' <<<"$reply" | sort -u)
if (( $(grep -c . <<<"$answers") > 1 )); then
  echo "FAIL: Placement answered one question with different answers:" >&2
  echo "$answers" >&2
  exit 1
fi
answer=$(head -n 1 <<<"$answers")
spawn=$(jq -r '.payload.server // empty' <<<"$answer" 2>/dev/null)
site=$(jq -r '.payload.site // empty' <<<"$answer" 2>/dev/null)
if [[ -z $spawn || $site != spawn ]]; then
  echo "FAIL: Placement did not send a new player to Spawn: ${answer:-no answer}" >&2
  echo "$reply" >&2
  cat "$errors" >&2
  exit 1
fi
rm -f "$errors"
for pod in $(kubectl -n "$NS" get pods -l app.kubernetes.io/component=proxy -o name); do
  grep -q "Added server '$spawn'" <(kubectl -n "$NS" logs "$pod" -c proxy) || { echo "FAIL: $pod does not know $spawn" >&2; exit 1; }
done
echo "ok: Placement sends a new player to $spawn, which every proxy knows"

# Paper servers run on game nodes, everything else in the namespace on core nodes.
game_nodes=$(kubectl get nodes -l betterpvp.net/game=true -o jsonpath='{.items[*].metadata.name}')
core_nodes=$(kubectl get nodes -l betterpvp.net/core=true -o jsonpath='{.items[*].metadata.name}')
while read -r pod node agones component; do
  [[ -n $pod ]] || continue
  if [[ $agones == gameserver && $component != proxy ]]; then nodes=$game_nodes kind=game; else nodes=$core_nodes kind=core; fi
  [[ " $nodes " == *" $node "* ]] || { echo "FAIL: $pod runs on $node, which is not a $kind node" >&2; exit 1; }
done < <(kubectl -n "$NS" get pods --field-selector=status.phase=Running \
  -o jsonpath='{range .items[*]}{.metadata.name} {.spec.nodeName} {.metadata.labels.agones\.dev/role} {.metadata.labels.app\.kubernetes\.io/component}{"\n"}{end}')
echo "ok: every pod runs on its kind of node"

# A server list ping through the load balancer, which only a proxy answers.
if [[ $TARGET == k3d ]]; then
  address=127.0.0.1
else
  address=$(kubectl -n "$NS" get services -l app.kubernetes.io/component=proxy \
    -o jsonpath='{.items[0].status.loadBalancer.ingress[0].ip}{.items[0].status.loadBalancer.ingress[0].hostname}')
  [[ -n $address ]] || { echo "FAIL: the proxy service has no load balancer address" >&2; exit 1; }
fi
py=$(command -v python3 || command -v python) || { echo "python is needed for the ping" >&2; exit 1; }
for _ in $(seq 12); do
  status=$("$py" "$(dirname "$0")/ping.py" "$address" 25565 2>&1 || true)
  [[ $status == *'"name"'* ]] && break
  sleep 5
done
if [[ $status != *'"name"'* ]]; then
  echo "FAIL: $address:25565 did not answer a server list ping: $status" >&2
  exit 1
fi
echo "ok: $address:25565 answers through a proxy: $status"
