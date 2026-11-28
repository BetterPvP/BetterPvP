#!/usr/bin/env bash
# Brings up the network: Agones, Shulker, NATS, Postgres, two Velocity proxies and a fleet per role.
# On a local k3d cluster by default, or with TARGET=k3s on the production cluster kubectl points at (deploy/NODES.md).
# Safe to run again: it upgrades what is there. See deploy/README.md for the variables.
set -euo pipefail
cd "$(dirname "$0")"

CLUSTER=${CLUSTER:-bpvp}
NS=bpvp
TARGET=${TARGET:-k3d}
[[ $TARGET == k3d || $TARGET == k3s ]] || { echo "TARGET is k3d or k3s" >&2; exit 1; }
if [[ $TARGET == k3s && ( ${BPVP_BUILD_LOCAL:-} == 1 || ${BPVP_IMAGE_LOCAL:-} == 1 ) ]]; then
  echo "TARGET=k3s pulls its images from a registry, so BPVP_BUILD_LOCAL and BPVP_IMAGE_LOCAL do not apply" >&2
  exit 1
fi
# BPVP_BUILD_LOCAL=1 builds every image from this checkout (deploy/build-local.sh) instead of pulling them.
if [[ ${BPVP_BUILD_LOCAL:-} == 1 ]]; then
  REGISTRY=bpvp.local
  TAG=${BPVP_TAG:-local}
  BPVP_IMAGE_LOCAL=1
else
  REGISTRY=ghcr.io/betterpvp
  TAG=${BPVP_TAG:-network-preview}
fi
IMAGE=${BPVP_IMAGE:-$REGISTRY/server:$TAG}
SERVICES=${SERVICES:-placement-service clans-service ledger-service sessions-service}
SERVER_MEMORY=${SERVER_MEMORY:-3Gi}
# What a server really uses, so the scheduler does not put more on a node than it can hold.
SERVER_MEMORY_REQUEST=${SERVER_MEMORY_REQUEST:-2200Mi}
ROLES=${ROLES:-spawn resource camp dungeon event}
K3S_IMAGE=rancher/k3s:v1.34.13-k3s1
AGONES_VERSION=1.62.0
SHULKER_VERSION=v0.13.0
NATS_VERSION=2.15.3
CNPG_VERSION=0.29.2
LONGHORN_VERSION=1.13.0
METALLB_VERSION=0.16.2
KPS_VERSION=94.2.0
LOKI_VERSION=7.7.0
ALLOY_VERSION=1.16.0
HEADLAMP_VERSION=0.46.0
OBSERVABILITY=${OBSERVABILITY:-1}
# POSTGRES=managed points every service and server at a managed Postgres from the postgres-managed secret instead of the
# in-cluster one (deploy/README.md).
POSTGRES=${POSTGRES:-cluster}
if [[ $POSTGRES == cluster ]]; then
  DB_SECRET=postgres-app
  DB_PARAMS=sslmode=prefer
elif [[ $POSTGRES == managed ]]; then
  DB_SECRET=postgres-managed
  # A transaction pooler can run each transaction on a different connection, so nothing is prepared on the server.
  DB_PARAMS='sslmode=require&prepareThreshold=0'
else
  echo "POSTGRES is cluster or managed" >&2
  exit 1
fi
CACHE=${XDG_CACHE_HOME:-$HOME/.cache}/bpvp-deploy

tools=(kubectl helm git jq)
[[ $TARGET == k3d ]] && tools+=(docker k3d)
for tool in "${tools[@]}"; do
  command -v "$tool" >/dev/null || { echo "$tool is not installed" >&2; exit 1; }
done

step() { echo; echo "== $*"; }

if [[ $TARGET == k3d ]]; then
  step "Cluster $CLUSTER"
  if ! k3d cluster list "$CLUSTER" >/dev/null 2>&1; then
    # The node gets the host's RAM less 6 GB unless NODE_MEMORY says otherwise, and evicts pods before it runs out.
    if [[ -z ${NODE_MEMORY:-} ]]; then
      host_kb=$(awk '/^MemTotal:/ {print $2}' /proc/meminfo 2>/dev/null || echo 0)
      (( host_kb > 10 * 1024 * 1024 )) && NODE_MEMORY=$(( host_kb / 1024 / 1024 - 6 ))g
    fi
    memory=()
    if [[ -n ${NODE_MEMORY:-} ]]; then
      echo "node memory $NODE_MEMORY"
      memory=(--servers-memory "$NODE_MEMORY")
    fi
    k3d cluster create "$CLUSTER" --image "$K3S_IMAGE" -p "25565:25565@loadbalancer" "${memory[@]}" \
      --k3s-arg "--disable=traefik@server:0" \
      --k3s-arg "--kubelet-arg=eviction-hard=memory.available<1Gi@server:0" --wait
  fi
  kubectl config use-context "k3d-$CLUSTER" >/dev/null
  # A local node nobody labelled runs everything.
  kubectl label nodes -l '!betterpvp.net/core,!betterpvp.net/game' betterpvp.net/core=true betterpvp.net/game=true >/dev/null
else
  step "Cluster $(kubectl config current-context)"
  kubectl get nodes -L betterpvp.net/core,betterpvp.net/game
  [[ -n $(kubectl get nodes -l betterpvp.net/core=true -o name) ]] || { echo "no node is labelled betterpvp.net/core=true" >&2; exit 1; }
  [[ -n $(kubectl get nodes -l betterpvp.net/game=true -o name) ]] || { echo "no node is labelled betterpvp.net/game=true" >&2; exit 1; }
fi
kubectl create namespace "$NS" --dry-run=client -o yaml | kubectl apply -f - >/dev/null
kubectl create namespace shulker-system --dry-run=client -o yaml | kubectl apply -f - >/dev/null

service_image() { echo "$REGISTRY/$1:${SERVICE_TAG:-$TAG}"; }
PROXY_IMAGE=${BPVP_PROXY_IMAGE:-$(service_image proxy)}

step "Images"
if [[ ${BPVP_BUILD_LOCAL:-} == 1 && ${BPVP_SKIP_BUILD:-} != 1 ]]; then
  SERVICES=$SERVICES ./build-local.sh "$TAG"
fi
if [[ ${BPVP_IMAGE_LOCAL:-} == 1 ]]; then
  images=("$IMAGE" "$PROXY_IMAGE")
  for service in $SERVICES; do images+=("$(service_image "$service")"); done
  k3d image import -c "$CLUSTER" "${images[@]}"
  pull_policy=Never
else
  pull_policy=IfNotPresent
fi

step "Secrets"
if [[ -n ${GHCR_TOKEN:-} ]]; then
  kubectl -n "$NS" create secret docker-registry ghcr --docker-server=ghcr.io \
    --docker-username="${GHCR_USER:?GHCR_USER is needed with GHCR_TOKEN}" --docker-password="$GHCR_TOKEN" \
    --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  echo "ghcr pull secret set"
elif [[ $pull_policy != Never ]]; then
  echo "GHCR_TOKEN is not set, so the cluster can only pull a public image" >&2
fi
if [[ -n ${ASSETS_BUCKET:-} ]]; then
  kubectl -n "$NS" create secret generic assets --from-literal=bucket="$ASSETS_BUCKET" \
    --from-literal=access-key-id="${ASSETS_AWS_ACCESS_KEY_ID:?}" \
    --from-literal=secret-access-key="${ASSETS_AWS_SECRET_ACCESS_KEY:?}" \
    --from-literal=restic-password="${ASSETS_RESTIC_PASSWORD:?}" \
    --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  echo "assets secret set"
fi
if [[ $POSTGRES == managed ]]; then
  keys=$(kubectl -n "$NS" get secret postgres-managed -o json 2>/dev/null | jq -r '.data // {} | keys | join(" ")') || true
  for key in host port username password; do
    [[ " $keys " == *" $key "* ]] || { echo "the postgres-managed secret has no $key (deploy/README.md)" >&2; exit 1; }
  done
  echo "managed Postgres secret found"
fi

helm repo add agones https://agones.dev/chart/stable --force-update >/dev/null
helm repo add nats https://nats-io.github.io/k8s/helm/charts/ --force-update >/dev/null

if [[ $TARGET == k3s ]]; then
  step "Longhorn $LONGHORN_VERSION"
  helm repo add longhorn https://charts.longhorn.io --force-update >/dev/null
  helm upgrade --install longhorn longhorn/longhorn --version "$LONGHORN_VERSION" -n longhorn-system --create-namespace \
    -f values/production/longhorn.yaml --set persistence.defaultClassReplicaCount="${STORAGE_REPLICAS:-2}" \
    --wait --timeout 15m

  LOAD_BALANCER=${LOAD_BALANCER:-metallb}
  step "Load balancer: $LOAD_BALANCER"
  if [[ $LOAD_BALANCER == metallb ]]; then
    helm repo add metallb https://metallb.github.io/metallb --force-update >/dev/null
    helm upgrade --install metallb metallb/metallb --version "$METALLB_VERSION" -n metallb-system --create-namespace \
      -f values/production/metallb.yaml --wait --timeout 10m
    jq -n --arg addresses "${METALLB_ADDRESSES:?METALLB_ADDRESSES is needed with LOAD_BALANCER=metallb}" '
      {apiVersion: "metallb.io/v1beta1", kind: "IPAddressPool", metadata: {name: "proxies", namespace: "metallb-system"},
       spec: {addresses: ($addresses | split(",") | map(gsub(" "; "")))}},
      {apiVersion: "metallb.io/v1beta1", kind: "L2Advertisement", metadata: {name: "proxies", namespace: "metallb-system"},
       spec: {ipAddressPools: ["proxies"]}}' | kubectl apply -f -
  elif [[ $LOAD_BALANCER == provider ]]; then
    echo "the provider's cloud controller gives the proxies their address"
  else
    echo "LOAD_BALANCER is metallb or provider" >&2
    exit 1
  fi
fi

step "Agones $AGONES_VERSION"
helm upgrade --install agones agones/agones --version "$AGONES_VERSION" -n agones-system --create-namespace \
  -f values/agones.yaml -f values/nodes/agones.yaml --wait --timeout 10m

if [[ $POSTGRES == cluster ]]; then
  step "CloudNativePG $CNPG_VERSION"
  helm repo add cnpg https://cloudnative-pg.github.io/charts --force-update >/dev/null
  helm upgrade --install cnpg cnpg/cloudnative-pg --version "$CNPG_VERSION" -n cnpg-system --create-namespace \
    -f values/cnpg.yaml -f values/nodes/cnpg.yaml --wait --timeout 10m
fi

step "NATS $NATS_VERSION"
helm upgrade --install nats nats/nats --version "$NATS_VERSION" -n "$NS" -f values/nats.yaml -f values/nodes/nats.yaml --wait --timeout 10m

step "Shulker $SHULKER_VERSION"
shulker=$CACHE/shulker-$SHULKER_VERSION
if [[ ! -d $shulker ]]; then
  mkdir -p "$CACHE"
  git clone -q --depth 1 -b "$SHULKER_VERSION" https://github.com/jeremylvln/Shulker.git "$shulker"
fi
helm upgrade --install shulker "$shulker/kube/helm" -n shulker-system -f values/shulker.yaml -f values/nodes/shulker.yaml --wait --timeout 10m

if [[ $POSTGRES == cluster ]]; then
  step "Postgres"
  kubectl apply -f manifests/postgres.yaml
  kubectl -n "$NS" wait --for=condition=Ready cluster/postgres --timeout=10m
fi
db=(-e "s|__DB_SECRET__|$DB_SECRET|" -e "s|__DB_PARAMS__|${DB_PARAMS//&/'\&'}|")

step "Services: $SERVICES"
# Clusters made before the rename still run orchestration-service
kubectl -n "$NS" delete deployment,service,configmap,rolebinding,role,serviceaccount orchestration-service --ignore-not-found
kubectl -n "$NS" create configmap placement-service --from-file=config.toml=manifests/services/placement-service.toml --dry-run=client -o yaml | kubectl apply -f -
for service in $SERVICES; do
  [[ -f manifests/services/$service.yaml ]] || { echo "no manifests/services/$service.yaml" >&2; exit 1; }
  sed -e "s|__IMAGE__|$(service_image "$service")|" -e "s|__PULL_POLICY__|$pull_policy|" "${db[@]}" \
    "manifests/services/$service.yaml" |
    kubectl apply -f -
done

step "Proxies and servers"
kubectl apply -f manifests/shulker-redis.yaml
sed -e "s|__PROXY_IMAGE__|$PROXY_IMAGE|" -e "s|__PULL_POLICY__|$pull_policy|" manifests/network.yaml | kubectl apply -f -
sed -e "s|__IMAGE__|$IMAGE|" -e "s|__PULL_POLICY__|$pull_policy|" -e "s|__SERVER_MEMORY__|$SERVER_MEMORY|" \
  -e "s|__SERVER_MEMORY_REQUEST__|$SERVER_MEMORY_REQUEST|" \
  "${db[@]}" manifests/servers.yaml | kubectl apply -f -

# Shulker keeps each <role>-template Fleet at no replicas, because it resets replicas whenever it reconciles. The role's
# own Fleet copies that template and adds the counters core reports, loose health, a stop grace, a console
# (kubectl attach -i) for admin commands and the metrics port.
for role in $ROLES; do
  f=$(jq -c --arg r "$role" '.[$r] // empty' manifests/fleets.json)
  [[ -n $f ]] || { echo "unknown role $role in ROLES" >&2; exit 1; }
  for _ in $(seq 60); do kubectl -n "$NS" get fleet "$role-template" >/dev/null 2>&1 && break; sleep 2; done
  kubectl -n "$NS" get fleet "$role-template" -o json | jq --arg role "$role" --argjson f "$f" '{
    apiVersion, kind,
    metadata: {name: $role, namespace: .metadata.namespace, labels: (.metadata.labels + {"betterpvp.net/role": $role})},
    spec: (.spec
      | .replicas = $f.replicas
      | .template.metadata.labels["betterpvp.net/role"] = $role
      | .template.spec.counters = ($f.counters | map_values({count: 0, capacity: .}))
      | .template.spec.health = {disabled: false, initialDelaySeconds: 180, periodSeconds: 15, failureThreshold: 12}
      | .template.spec.template.spec.terminationGracePeriodSeconds = 45
      | .template.spec.template.spec.nodeSelector = ((.template.spec.template.spec.nodeSelector // {}) + {"betterpvp.net/game": "true"})
      | .template.spec.template.spec.containers |= map(if .name == "minecraft-server"
          then .stdin = true | .ports = ((.ports // []) + [{name: "metrics", containerPort: 9464}] | unique_by(.name))
          else . end))
  }' | kubectl apply -f -
  if jq -e '.buffer' <<<"$f" >/dev/null; then
    # BUFFER_MAX caps every role's servers, for a machine that cannot hold the spares.
    jq -n --arg role "$role" --arg ns "$NS" --argjson f "$f" --argjson max "${BUFFER_MAX:-0}" '{
      apiVersion: "autoscaling.agones.dev/v1", kind: "FleetAutoscaler",
      metadata: {name: $role, namespace: $ns},
      spec: {fleetName: $role, policy: {type: "Buffer", buffer: (if $max > 0
        then $f.buffer | .maxReplicas = ([.maxReplicas, $max] | min) | .minReplicas = ([.minReplicas, $max] | min)
        else $f.buffer end)}}
    }' | kubectl apply -f -
  fi
done
# Roles left out of ROLES stop.
for role in $(jq -j 'keys | join(" ")' manifests/fleets.json); do
  [[ " $ROLES " == *" $role "* ]] && continue
  kubectl -n "$NS" delete fleetautoscaler "$role" --ignore-not-found
  kubectl -n "$NS" delete fleet "$role" --ignore-not-found
done
# The hub role is gone. Delete its fleet if the cluster still has one
kubectl -n "$NS" delete fleetautoscaler hub --ignore-not-found
kubectl -n "$NS" delete fleet hub --ignore-not-found
kubectl -n "$NS" delete minecraftserverfleet hub-template --ignore-not-found

observability() {
  step "Observability: Prometheus $KPS_VERSION, Loki $LOKI_VERSION, Alloy $ALLOY_VERSION, Headlamp $HEADLAMP_VERSION"
  helm repo add prometheus-community https://prometheus-community.github.io/helm-charts --force-update >/dev/null
  helm repo add grafana https://grafana.github.io/helm-charts --force-update >/dev/null
  helm repo add headlamp https://kubernetes-sigs.github.io/headlamp/ --force-update >/dev/null
  kubectl create namespace monitoring --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  # Grafana's admin password is made once here and never leaves the cluster.
  if ! kubectl -n monitoring get secret grafana-admin >/dev/null 2>&1; then
    kubectl -n monitoring create secret generic grafana-admin --from-literal=admin-user=admin       --from-literal=admin-password="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')" >/dev/null
  fi
  helm upgrade --install monitoring prometheus-community/kube-prometheus-stack --version "$KPS_VERSION" -n monitoring     -f values/kube-prometheus-stack.yaml -f values/nodes/kube-prometheus-stack.yaml --wait --timeout 10m
  helm upgrade --install loki grafana/loki --version "$LOKI_VERSION" -n monitoring -f values/loki.yaml -f values/nodes/loki.yaml --wait --timeout 10m
  helm upgrade --install alloy grafana/alloy --version "$ALLOY_VERSION" -n monitoring -f values/alloy.yaml --wait --timeout 10m
  helm upgrade --install headlamp headlamp/headlamp --version "$HEADLAMP_VERSION" -n monitoring -f values/nodes/headlamp.yaml --wait --timeout 10m
  kubectl apply -f manifests/monitoring/podmonitors.yaml
  kubectl -n monitoring create configmap bpvp-dashboards --from-file=manifests/monitoring/dashboards     --dry-run=client -o yaml | kubectl label --local -f - grafana_dashboard=1 -o yaml | kubectl apply -f -
}
# Monitoring never stops the network from coming up. The subshell runs outside a condition so set -e still stops it.
if [[ $OBSERVABILITY == 1 ]]; then
  set +e
  (observability)
  failed=$?
  set -e
  if (( failed )); then
    echo "WARNING: observability did not come up. The network is unaffected. Run up.sh again to retry it." >&2
  fi
fi

step "Status"
kubectl -n "$NS" get fleets
echo
kubectl -n "$NS" get deployments
echo
echo "Servers take a few minutes to start. deploy/check.sh waits for every fleet to be Ready."
if [[ $TARGET == k3d ]]; then
  echo "Join at localhost:25565."
else
  echo "Join at the proxy address: kubectl -n $NS get services -l app.kubernetes.io/component=proxy"
fi
