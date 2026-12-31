#!/usr/bin/env bash
# The network on one PC, in a k3d cluster that Tilt shows and keeps up to date. On Windows, run it in Git Bash.
#   deploy/local.sh up                starts everything, or picks up where down left it
#   deploy/local.sh down              stops everything and frees its memory. Data is kept
#   deploy/local.sh status            one line for each server
#   deploy/local.sh start <role>      starts a server of a role, as a player travelling there does
#   deploy/local.sh stop <role>       stops the servers of a role
#   deploy/local.sh push <role>       builds this checkout's plugins and starts the role's server with them
#   deploy/local.sh swap <role>       builds and swaps changed classes into the server a push started, with no restart
#   deploy/local.sh reset <role>      puts the role back on the plugins of its image
#   deploy/local.sh log <role> [n]    the last n lines of its newest server that are warnings or worse, 20 by default
#   deploy/local.sh times <role>      how long its newest server took to start: Paper and each plugin, slowest first
#   deploy/local.sh run <role> <command>   types a command into its console
#   deploy/local.sh monitoring <on|off>    Grafana and Headlamp, which take about 2 GB
#   deploy/local.sh use <commit>      runs the images CI built for a commit. ci goes back to the ones rolled out last
# See deploy/README.md.
set -euo pipefail
cd "$(dirname "$0")"
usage() { sed -n '3,15s/^#   //p' "$(basename "$0")" >&2; exit 1; }

# A cluster of its own, so a box made by up.sh on the same PC is never touched
cluster=bpvp-local
context=k3d-$cluster
# Not Tilt's usual port, which another project's Tilt may have
export TILT_PORT=10360
page=http://localhost:$TILT_PORT
tilt_log=${TMPDIR:-/tmp}/bpvp-tilt.log
tilt_pid=${TMPDIR:-/tmp}/bpvp-tilt.pid
k() { kubectl --context "$context" -n bpvp "$@"; }
role() { [[ ${1:-} =~ ^(spawn|resource|camp|dungeon|event|build)$ ]] || usage; }
running() { k get gameservers -l "betterpvp.net/role=$1" --sort-by=.metadata.creationTimestamp -o name | sed 's|.*/||' | tail -n 1; }

# Makes something in the cluster, or replaces it with what is given now
put() { k create "$@" --dry-run=client -o yaml | k apply -f - >/dev/null; }

# The charts Argo CD keeps in sync on a box, at the same versions and with the same settings
platform() {
  local name=$1 namespace=$2 line repo version chart settings files=()
  line=$(grep "^  $name: {" platform/values.yaml)
  repo=$(sed 's/.*repo: \([^,}]*\).*/\1/' <<<"$line")
  version=$(sed 's/.*version: \([^,}]*\).*/\1/' <<<"$line")
  settings=${name/#monitoring/kube-prometheus-stack}
  for file in "values/$settings.yaml" "values/nodes/$settings.yaml"; do [[ -f $file ]] && files+=(-f "$file"); done
  if [[ $line == *path:* ]]; then
    chart=$(mktemp -d)
    git -c advice.detachedHead=false clone -q --depth 1 -b "$version" "$repo" "$chart"
    set -- "$chart/$(sed 's/.*path: \([^,}]*\).*/\1/' <<<"$line")"
  else
    set -- "$(sed 's/.*chart: \([^,}]*\).*/\1/' <<<"$line")" --repo "$repo" --version "$version"
  fi
  # An install that was cut off, such as by a second press of a button, blocks every later one
  if [[ $(helm status "$name" --kube-context "$context" -n "$namespace" 2>/dev/null) == *"STATUS: pending-install"* ]]; then
    helm uninstall "$name" --kube-context "$context" -n "$namespace" >/dev/null
  fi
  helm upgrade --install "$name" "$@" --kube-context "$context" -n "$namespace" --create-namespace "${files[@]}" --wait --timeout 10m >/dev/null
  echo "$name $version"
}

up() {
  for tool in docker k3d kubectl helm tilt git jq; do
    command -v "$tool" >/dev/null || { echo "$tool is not installed" >&2; exit 1; }
  done
  docker info >/dev/null 2>&1 || { echo "Docker is not running, start Docker Desktop first" >&2; exit 1; }
  if k3d cluster list "$cluster" >/dev/null 2>&1; then
    k3d cluster start "$cluster" >/dev/null 2>&1
  else
    # A new cluster has no monitoring yet, whatever the last one had
    rm -f local/my-monitoring.yaml
    # What Docker has, less 1 GB, up to 14 GB. Pods are stopped before the node itself runs out
    local memory
    memory=$(( $(docker info --format '{{.MemTotal}}') / 1073741824 - 1 ))
    (( memory <= 14 )) || memory=14
    # Players join on every address. The cluster's own API stays on this PC
    k3d cluster create "$cluster" --image "$(sed -n 's/^K3S_IMAGE=//p' up.sh)" --api-port 127.0.0.1:6550 \
      -p "25565:25565@loadbalancer" --servers-memory "${NODE_MEMORY:-${memory}g}" --k3s-arg "--disable=traefik@server:0" \
      --k3s-arg "--kubelet-arg=eviction-hard=memory.available<1Gi@server:0" \
      --kubeconfig-switch-context=false --wait >/dev/null
  fi
  # The API answers a little after the cluster has started
  for _ in $(seq 60); do kubectl --context "$context" get nodes >/dev/null 2>&1 && break; sleep 1; done
  kubectl --context "$context" label nodes --all --overwrite betterpvp.net/core=true betterpvp.net/game=true >/dev/null
  put namespace bpvp
  put namespace shulker-system
  k get secret luckperms >/dev/null 2>&1 || k create secret generic luckperms --type=kubernetes.io/basic-auth \
    --from-literal=address=postgres-rw:5432 --from-literal=username=luckperms \
    --from-literal=password="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')" >/dev/null
  if [[ -n ${GHCR_TOKEN:-} ]]; then
    put secret docker-registry ghcr --docker-server=ghcr.io --docker-username="${GHCR_USER:?}" --docker-password="$GHCR_TOKEN"
  fi
  if [[ -n ${ASSETS_BUCKET:-} ]]; then
    put secret generic assets --from-literal=bucket="$ASSETS_BUCKET" --from-literal=access-key-id="${ASSETS_AWS_ACCESS_KEY_ID:?}" \
      --from-literal=secret-access-key="${ASSETS_AWS_SECRET_ACCESS_KEY:?}" --from-literal=restic-password="${ASSETS_RESTIC_PASSWORD:?}"
  fi
  # Only when a version or a setting changed since the last time
  local installed
  installed=$(cat platform/values.yaml values/{agones,shulker,nats,cnpg}.yaml values/nodes/{agones,shulker,nats,cnpg}.yaml | cksum | cut -d' ' -f1)
  if [[ $(k get configmap local-platform -o 'jsonpath={.data.installed}' 2>/dev/null) != "$installed" ]]; then
    platform agones agones-system
    platform cnpg cnpg-system
    platform shulker shulker-system
    platform nats bpvp
    put configmap local-platform --from-literal=installed="$installed"
  fi
  # Tilt doesn't retry what it can't apply, and applying needs the webhooks of these
  for namespace in kube-system agones-system cnpg-system shulker-system; do
    kubectl --context "$context" -n "$namespace" wait deployment --all --for=condition=Available --timeout=300s >/dev/null
  done
  if ! curl -fs -o /dev/null "$page"; then
    # Tilt keeps running after this script
    nohup tilt up --context "$context" -f local/Tiltfile >"$tilt_log" 2>&1 </dev/null &
    echo $! >"$tilt_pid"
  fi
  # Tilt's page answers before it has read the Tiltfile
  for _ in $(seq 120); do tilt get uiresource fleet-sync >/dev/null 2>&1 && break; sleep 1; done
  tilt wait --for=condition=Ready --timeout=600s uiresource/placement-service uiresource/clans-service uiresource/fleet-sync >/dev/null
  # After a stop the old proxy's pod goes away first, and a wait fails when its pod does
  local deadline=$((SECONDS + 300))
  until k wait pod -l app.kubernetes.io/component=proxy --for=condition=Ready --timeout=10s >/dev/null 2>&1; do
    (( SECONDS < deadline )) || { echo "the proxy didn't start, see $page" >&2; exit 1; }
    sleep 2
  done
  echo "up. Join at localhost:25565, see everything at $page"
}

case ${1:-} in
  up) up ;;
  down)
    # Never tilt down or tilt disable: those delete what they stop
    if [[ -f $tilt_pid && $(ps -p "$(cat "$tilt_pid")" 2>/dev/null) == *tilt* ]]; then kill "$(cat "$tilt_pid")"; fi
    rm -f "$tilt_pid"
    # Servers save and close their camps before they go
    k scale fleet -l betterpvp.net/role --replicas 0 >/dev/null 2>&1 || true
    k delete gameservers -l betterpvp.net/role --timeout=150s >/dev/null || true
    k3d cluster stop "$cluster" >/dev/null 2>&1
    echo "down. deploy/local.sh up picks up where it stopped"
    ;;
  status)
    k get gameservers -l betterpvp.net/role -o jsonpath='{range .items[*]}{.metadata.name}{" "}{.status.state}{" players "}{.status.counters.players.count}{" camps "}{.status.counters.camp-slots.count}{"\n"}{end}' | grep . || echo "no server is running"
    BPVP_BOX=local BPVP_CONTEXT=$context ./dev.sh status | grep ' with ' || true
    ;;
  start) role "${2:-}"; k scale fleet "$2" --replicas 1 ;;
  stop)
    role "${2:-}"
    k scale fleet "$2" --replicas 0 >/dev/null
    k delete gameservers -l "betterpvp.net/role=$2" --wait=false
    ;;
  push | swap | reset)
    role "${2:-}"
    BPVP_BOX=local BPVP_CONTEXT=$context ./dev.sh "$1" "$2"
    ;;
  log)
    role "${2:-}"
    server=$(running "$2")
    [[ -n $server ]] || { echo "no $2 server is running"; exit 0; }
    k logs "$server" -c minecraft-server | grep -E 'WARN|ERROR|Exception|Caused by' | tail -n "${3:-20}" | cut -c1-300 || true
    ;;
  times)
    role "${2:-}"
    server=$(running "$2")
    [[ -n $server ]] || { echo "no $2 server is running"; exit 0; }
    # Kept with those of earlier starts, to compare with
    k logs "$server" -c minecraft-server --timestamps | awk -v server="$server" -f local/start-times.awk |
      sort -t$'\t' -k4,4nr | tee -a local/start-times.tsv | cut -f4-
    ;;
  run)
    role "${2:-}"
    server=$(running "$2")
    [[ -n $server ]] || { echo "no $2 server is running" >&2; exit 1; }
    { printf '%s\n' "${*:3}"; sleep 2; } | timeout 5 kubectl --context "$context" -n bpvp attach -i "$server" -c minecraft-server 2>/dev/null | tail -n 20 || true
    ;;
  monitoring)
    # The charts have to be there before Tilt applies what uses them, and leave after it let go
    if [[ ${2:-} == on ]]; then
      put namespace monitoring
      kubectl --context "$context" -n monitoring get secret grafana-admin >/dev/null 2>&1 ||
        kubectl --context "$context" -n monitoring create secret generic grafana-admin --from-literal=admin-user=admin \
          --from-literal=admin-password="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')" >/dev/null
      for chart in monitoring loki alloy headlamp; do platform "$chart" monitoring; done
      echo 'monitoring: true' > local/my-monitoring.yaml
    elif [[ ${2:-} == off ]]; then
      rm -f local/my-monitoring.yaml
      helm uninstall --kube-context "$context" -n monitoring --ignore-not-found headlamp alloy loki monitoring >/dev/null
    else
      usage
    fi
    ;;
  use)
    if [[ ${2:-} == ci ]]; then
      rm -f local/my-values.yaml
    else
      commit=$(git rev-parse --verify "${2:?$(usage)}^{commit}")
      printf 'image:\n  tag: %s\n' "$commit" > local/my-values.yaml
    fi
    echo "Tilt puts it on every server that starts from now on"
    ;;
  *) usage ;;
esac
