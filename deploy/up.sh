#!/usr/bin/env bash
# Sets up a box end to end: the cluster, its secrets and Argo CD, which then installs and keeps in sync everything in
# deploy/platform from git. On a local k3d cluster by default, or with TARGET=k3s on the cluster kubectl points at
# (deploy/NODES.md). Safe to run again: settings given here are kept for the next run. See deploy/README.md.
set -euo pipefail
cd "$(dirname "$0")"

CLUSTER=${CLUSTER:-bpvp}
NS=bpvp
TARGET=${TARGET:-k3d}
[[ $TARGET == k3d || $TARGET == k3s ]] || { echo "TARGET is k3d or k3s" >&2; exit 1; }
if [[ $TARGET == k3s && ${BPVP_BUILD_LOCAL:-} == 1 ]]; then
  echo "TARGET=k3s pulls its images from a registry, so BPVP_BUILD_LOCAL does not apply" >&2
  exit 1
fi
K3S_IMAGE=rancher/k3s:v1.34.13-k3s1
ARGOCD_VERSION=$(sed -n 's/^ *argocd: {.*version: \([^,}]*\)}.*/\1/p' platform/values.yaml)

tools=(kubectl helm jq)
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
for namespace in "$NS" shulker-system monitoring argocd; do
  kubectl create namespace "$namespace" --dry-run=client -o yaml | kubectl apply -f - >/dev/null
done

step "Settings"
# Each run starts from the settings the last one left in the platform Application, so a variable given once stays.
settings=$(kubectl -n argocd get application platform -o json 2>/dev/null | jq '.spec.source.helm.valuesObject // {}' || echo '{}')
set_value() { settings=$(jq --argjson v "$2" "$1 = \$v" <<<"$settings"); }
set_string() { set_value "$1" "$(jq -n --arg v "$2" '$v')"; }
list() { jq -nc --arg v "$1" '$v | split(" ") | map(select(. != ""))'; }

set_string .target "$TARGET"
[[ -n ${POSTGRES:-} ]] && set_string .postgres "$POSTGRES"
[[ -n ${ROLLOUT:-} ]] && set_string .rollout "$ROLLOUT"
[[ -n ${OBSERVABILITY:-} ]] && set_value .monitoring "$([[ $OBSERVABILITY == 1 ]] && echo true || echo false)"
# Given but empty turns alerts off
[[ -n ${ALERTS_WEBHOOK+given} ]] && set_value .alerts "$([[ -n $ALERTS_WEBHOOK ]] && echo true || echo false)"
[[ -n ${LOAD_BALANCER:-} ]] && set_string .loadBalancer "$LOAD_BALANCER"
[[ -n ${METALLB_ADDRESSES:-} ]] && set_string .metallbAddresses "$METALLB_ADDRESSES"
[[ -n ${STORAGE_REPLICAS:-} ]] && set_value .storageReplicas "$STORAGE_REPLICAS"
[[ -n ${ROLES:-} ]] && set_value .network.roles "$(list "$ROLES")"
[[ -n ${SERVICES:-} ]] && set_value .network.services "$(list "$SERVICES")"
[[ -n ${BUFFER_MAX:-} ]] && set_value .network.bufferMax "$BUFFER_MAX"
[[ -n ${PUBLIC_ADDRESS:-} ]] && set_string .network.publicAddress "$PUBLIC_ADDRESS"
[[ -n ${SERVER_MEMORY:-} ]] && set_string .network.server.memory "$SERVER_MEMORY"
[[ -n ${SERVER_MEMORY_REQUEST:-} ]] && set_string .network.server.memoryRequest "$SERVER_MEMORY_REQUEST"
[[ -n ${BPVP_REPO:-} ]] && set_string .repo "$BPVP_REPO"
if [[ -n ${BPVP_REVISION:-} ]]; then
  set_string .revision "$BPVP_REVISION"
elif [[ $(jq -r '.revision // ""' <<<"$settings") == network/preview ]]; then
  echo "this box followed network/preview, which deploys no longer use, so it follows camps/main now"
  set_string .revision camps/main
fi

# BPVP_BUILD_LOCAL=1 builds every image from this checkout (deploy/build-local.sh) and imports it into the cluster.
# BPVP_TAG pins every image to one tag, and BPVP_TAG=ci goes back to the commit CI pushed last. A full commit SHA also
# pins the charts Argo CD renders to that commit, so the box runs one commit as a whole, and ci restores the revision
# the box followed before. A short SHA is refused, since Argo CD cannot always resolve one.
if [[ ${BPVP_BUILD_LOCAL:-} == 1 ]]; then
  if [[ ${BPVP_SKIP_BUILD:-} == 1 ]]; then
    TAG=${BPVP_TAG:-$(jq -r '.network.image.tag // "local"' <<<"$settings")}
  else
    # A new tag for each build, so Argo CD sees a change and rolls it out.
    TAG=${BPVP_TAG:-local-$(date +%s)}
  fi
  set_value .network.image "$(jq -n --arg t "$TAG" '{registry: "bpvp.local", tag: $t, pullPolicy: "Never"}')"
elif [[ ${BPVP_TAG:-} == ci ]]; then
  settings=$(jq 'del(.network.image)' <<<"$settings")
  pinned_from=$(jq -r '.pinnedFrom // empty' <<<"$settings")
  if [[ -n $pinned_from && -z ${BPVP_REVISION:-} ]]; then
    echo "the charts follow $pinned_from again"
    set_string .revision "$pinned_from"
  fi
  settings=$(jq 'del(.pinnedFrom)' <<<"$settings")
elif [[ -n ${BPVP_TAG:-} ]]; then
  if [[ $BPVP_TAG =~ ^[0-9a-f]{7,39}$ ]]; then
    echo "BPVP_TAG=$BPVP_TAG looks like a short commit. Pin the full one: BPVP_TAG=\$(git rev-parse $BPVP_TAG)" >&2
    exit 1
  fi
  set_value .network.image "$(jq -n --arg t "$BPVP_TAG" '{tag: $t}')"
  if [[ $BPVP_TAG =~ ^[0-9a-f]{40}$ && -z ${BPVP_REVISION:-} ]]; then
    # Remember what the box followed before the first pin, so BPVP_TAG=ci can go back to it
    [[ -n $(jq -r '.pinnedFrom // empty' <<<"$settings") ]] ||
      set_string .pinnedFrom "$(jq -r '.revision // "camps/main"' <<<"$settings")"
    set_string .revision "$BPVP_TAG"
    echo "the charts are rendered from $BPVP_TAG too"
  fi
elif [[ $(jq -r '.network.image.registry // ""' <<<"$settings") == bpvp.local ]]; then
  echo "still running the images built here, BPVP_TAG=ci follows CI again"
fi
jq . <<<"$settings"
postgres=$(jq -r '.postgres // "cluster"' <<<"$settings")
[[ $postgres == cluster || $postgres == managed ]] || { echo "POSTGRES is cluster or managed" >&2; exit 1; }
rollout=$(jq -r '.rollout // "instant"' <<<"$settings")
case $rollout in
  auto | manual)
    renamed=$([[ $rollout == auto ]] && echo instant || echo approved)
    echo "warning: ROLLOUT=$rollout is now called $renamed, storing $renamed" >&2
    rollout=$renamed
    set_string .rollout "$rollout"
    ;;
  instant | approved) ;;
  *) echo "ROLLOUT is instant or approved" >&2; exit 1 ;;
esac

if [[ ${BPVP_BUILD_LOCAL:-} == 1 ]]; then
  step "Images"
  services=$(jq -r '.network.services // ["placement-service", "clans-service", "ledger-service", "sessions-service"] | join(" ")' <<<"$settings")
  [[ ${BPVP_SKIP_BUILD:-} == 1 ]] || SERVICES=$services ./build-local.sh "$TAG"
  images=("bpvp.local/server:$TAG" "bpvp.local/proxy:$TAG")
  for service in $services; do images+=("bpvp.local/$service:$TAG"); done
  k3d image import -c "$CLUSTER" "${images[@]}"
fi

step "Secrets"
if [[ -n ${GHCR_TOKEN:-} ]]; then
  kubectl -n "$NS" create secret docker-registry ghcr --docker-server=ghcr.io \
    --docker-username="${GHCR_USER:?GHCR_USER is needed with GHCR_TOKEN}" --docker-password="$GHCR_TOKEN" \
    --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  echo "ghcr pull secret set"
elif ! kubectl -n "$NS" get secret ghcr >/dev/null 2>&1 && [[ ${BPVP_BUILD_LOCAL:-} != 1 ]]; then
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
if [[ -n ${BUILD_STORE_REPOSITORY:-} ]]; then
  kubectl -n "$NS" create secret generic build-store --from-literal=repository="$BUILD_STORE_REPOSITORY" \
    --from-literal=access-key-id="${BUILD_STORE_AWS_ACCESS_KEY_ID:?}" \
    --from-literal=secret-access-key="${BUILD_STORE_AWS_SECRET_ACCESS_KEY:?}" \
    --from-literal=restic-password="${BUILD_STORE_RESTIC_PASSWORD:?}" \
    --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  echo "build-store secret set"
fi
if [[ -n ${ASSETS_PUBLISH_AWS_ACCESS_KEY_ID:-} ]]; then
  kubectl -n "$NS" create secret generic assets-publish --from-literal=access-key-id="$ASSETS_PUBLISH_AWS_ACCESS_KEY_ID" \
    --from-literal=secret-access-key="${ASSETS_PUBLISH_AWS_SECRET_ACCESS_KEY:?}" \
    --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  echo "assets-publish secret set"
fi
if [[ -n ${GOLEM_WEBSITE_KEY:-} ]]; then
  kubectl -n "$NS" create secret generic golem-website --from-literal=address="${GOLEM_WEBSITE_ADDRESS:?}" \
    --from-literal=key="$GOLEM_WEBSITE_KEY" \
    --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  echo "golem-website secret set"
fi
if [[ -n ${ALERTS_WEBHOOK:-} ]]; then
  kubectl -n monitoring create secret generic alerts-webhook --from-literal=url="$ALERTS_WEBHOOK" \
    --dry-run=client -o yaml | kubectl apply -f - >/dev/null
  echo "alerts webhook set"
elif [[ -n ${ALERTS_WEBHOOK+given} ]]; then
  kubectl -n monitoring delete secret alerts-webhook --ignore-not-found
fi
if [[ $postgres == managed ]]; then
  keys=$(kubectl -n "$NS" get secret postgres-managed -o json 2>/dev/null | jq -r '.data // {} | keys | join(" ")') || true
  for key in host port username password; do
    [[ " $keys " == *" $key "* ]] || { echo "the postgres-managed secret has no $key (deploy/README.md)" >&2; exit 1; }
  done
  echo "managed Postgres secret found"
fi
# LuckPerms' login is made once here for the cluster's Postgres. Its password never leaves the cluster.
if ! kubectl -n "$NS" get secret luckperms >/dev/null 2>&1; then
  if [[ $postgres == managed ]]; then
    echo "there is no luckperms secret, so nobody can use the build server (deploy/README.md)" >&2
  else
    kubectl -n "$NS" create secret generic luckperms --type=kubernetes.io/basic-auth \
      --from-literal=address=postgres-rw:5432 --from-literal=username=luckperms \
      --from-literal=password="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')" >/dev/null
    echo "luckperms login made"
  fi
fi
# Without it the operator of a Postgres that already runs doesn't notice the secret, and makes no luckperms role
[[ $postgres == managed ]] || kubectl -n "$NS" label --overwrite secret luckperms cnpg.io/reload=true >/dev/null
# Grafana's admin password is made once here and never leaves the cluster.
if ! kubectl -n monitoring get secret grafana-admin >/dev/null 2>&1; then
  kubectl -n monitoring create secret generic grafana-admin --from-literal=admin-user=admin \
    --from-literal=admin-password="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')" >/dev/null
  echo "grafana admin password made"
fi

step "Argo CD"
# Installed once from here. After that the argocd Application keeps it at the version in deploy/platform.
if ! kubectl -n argocd get deployment argocd-server >/dev/null 2>&1; then
  helm repo add argo https://argoproj.github.io/argo-helm --force-update >/dev/null
  helm upgrade --install argocd argo/argo-cd --version "$ARGOCD_VERSION" -n argocd -f values/argocd.yaml --wait --timeout 10m
else
  echo "already installed"
fi
repo=$(jq -r '.repo // empty' <<<"$settings")
revision=$(jq -r '.revision // empty' <<<"$settings")
jq -n --argjson values "$settings" --arg repo "${repo:-https://github.com/BetterPvP/BetterPvP.git}" \
  --arg revision "${revision:-camps/main}" '{
  apiVersion: "argoproj.io/v1alpha1", kind: "Application",
  metadata: {name: "platform", namespace: "argocd"},
  spec: {
    project: "default",
    destination: {server: "https://kubernetes.default.svc", namespace: "argocd"},
    source: {repoURL: $repo, targetRevision: $revision, path: "deploy/platform", helm: {valuesObject: $values}},
    syncPolicy: {automated: {prune: true, selfHeal: true}, retry: {limit: -1, refresh: true, backoff: {duration: "20s", factor: 2, maxDuration: "3m"}}}
  }}' | kubectl apply -f -

if [[ ${FORWARDS:-1} == 1 ]] && command -v systemctl >/dev/null && [[ $EUID == 0 ]]; then
  step "Port forwards"
  ./forward/install.sh
fi

step "Sync"
if [[ $rollout == approved ]]; then
  for _ in $(seq 60); do
    kubectl -n argocd get application network >/dev/null 2>&1 && break
    sleep 5
  done
  if [[ -n $(kubectl -n argocd get application network -o jsonpath='{.status.history}' 2>/dev/null) ]]; then
    echo "rollout is approved, so changes to the network app wait for Sync in Argo CD"
    kubectl -n argocd get applications
    exit 0
  fi
  # An approved app never syncs by itself, so a new box gets its first sync from here.
  echo "rollout is approved and the network app has never synced, so syncing it once"
  kubectl -n argocd patch application network --type merge -p '{"operation": {"initiatedBy": {"username": "up.sh"},
    "sync": {"syncStrategy": {"hook": {}}}, "retry": {"limit": -1, "backoff": {"duration": "20s", "factor": 2, "maxDuration": "3m"}}}}' >/dev/null
fi
echo "Argo CD now installs the rest. Waiting up to 20 minutes for the network app."
for _ in $(seq 120); do
  kubectl -n argocd get application network >/dev/null 2>&1 &&
    [[ $(kubectl -n argocd get application network -o jsonpath='{.status.sync.status}') == Synced ]] && break
  sleep 10
done
kubectl -n argocd get applications
echo
echo "Servers take a few minutes to start. deploy/check.sh waits for every fleet to be Ready, deploy/logins.sh prints the logins."
if [[ $TARGET == k3d ]]; then
  echo "Join at localhost:25565."
else
  echo "Join at the proxy address: kubectl -n $NS get services -l app.kubernetes.io/component=proxy"
fi
