#!/usr/bin/env bash
# The half of deploy/dev.sh that runs on the box, or beside it for the network of deploy/local.sh. dev.sh copies it for
# each command, so nothing is installed.
#   box.sh digests <role> <jars>      what the role's newest server runs of <jars>, which the next command builds on
#   box.sh push <role> <label>        runs the role on those jars brought up to date with cut/, and on hotswap-agent.jar
#   box.sh swap <role>                swaps the changed classes of cut/ into the running server
#   box.sh reset <role>               puts the role back on the jars of its image
#   box.sh status                     the roles that run pushed jars
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
ns=bpvp
command=$1
role=${2:-}
if [[ $OSTYPE == @(msys|cygwin) ]]; then
  # Git Bash would turn a path on the node into one of Windows, and jq ends its lines like Windows does
  here=$(cygpath -m "$here")
  export MSYS_NO_PATHCONV=1
  jq() { command jq -b "$@"; }
fi

# Pushed jars live on the node itself, which only a k3d box has within reach. Production never runs unmerged jars.
context=${BPVP_CONTEXT:-$(command kubectl config current-context)}
kubectl() { command kubectl --context "$context" "$@"; }
[[ $context == k3d-* ]] || { echo "$context is not a k3d cluster, so nothing was changed" >&2; exit 1; }
node=$(kubectl get nodes -l betterpvp.net/game=true -o jsonpath='{.items[*].metadata.name}')
[[ $node != *" "* ]] || { echo "pushed jars need a cluster with one game node, this one has: $node" >&2; exit 1; }
# deploy/local.sh's network starts servers on demand and has no memory for two of a role
on_demand=
[[ $context != k3d-bpvp-local ]] || on_demand=1
# The agent dev.sh sends with each push watches this folder of the server
agent=hotswap-agent.jar
swaps=/tmp/bpvp-swap

if [[ -n $role ]]; then
  [[ $role =~ ^[a-z]+$ ]] && kubectl -n "$ns" get fleet "$role" >/dev/null 2>&1 && [[ $role != proxy ]] ||
    { echo "'$role' is not a server role that runs here" >&2; exit 1; }
fi
root=/var/lib/bpvp-dev/$role
# Git Bash has no flock
if [[ $command == push || $command == reset || $command == swap ]] && command -v flock >/dev/null; then
  exec 9> "/tmp/bpvp-dev-$role.lock"
  flock -n 9 || { echo "someone else is changing $role, waiting for them" >&2; flock 9; }
fi

# The folder of pushed jars the role's fleet mounts, or nothing
mounted() {
  kubectl -n "$ns" get fleet "$role" -o json |
    jq -r '.spec.template.spec.template.spec.volumes[]? | select(.name == "bpvp-dev") | .hostPath.path'
}

# The role's servers that run the fleet as it is now, oldest first, as "<state> <name>". One of an earlier push or image
# that is still up is left out.
servers() {
  local fleet
  fleet=$(kubectl -n "$ns" get fleet "$role" -o json | jq -c .spec.template)
  kubectl -n "$ns" get gameservers -l "betterpvp.net/role=$role" -o json | jq -r --argjson fleet "$fleet" '
    def runs: .spec.template.spec | [(.volumes[]? | select(.name == "bpvp-dev") | .hostPath.path),
      (.containers[] | select(.name == "minecraft-server") | .image)];
    [.items[] | select(.metadata.deletionTimestamp == null) | select(runs == ($fleet | runs))]
    | sort_by(.metadata.creationTimestamp)[] | "\(.status.state) \(.metadata.name)"'
}

# The names of those that are up
up() {
  local names
  names=$(servers | sed -n 's/^\(Ready\|Allocated\) //p')
  [[ -n $names ]] || { echo "no $role server is up on the role's current jars, a roll-out may still be running" >&2; return 1; }
  echo "$names"
}

in_pod() {
  local pod=$1
  shift
  kubectl -n "$ns" exec -i "$pod" -c minecraft-server -- "$@"
}

# Starts a pod that holds the jars the role's next server gets, for when none is up
reader() {
  local pod=bpvp-dev-$role
  kubectl -n "$ns" get fleet "$role" -o json | jq --arg pod "$pod" '.spec.template.spec.template.spec as $spec
    | ($spec.containers[] | select(.name == "minecraft-server")) as $server | {
      apiVersion: "v1", kind: "Pod", metadata: {name: $pod},
      spec: {restartPolicy: "Never", terminationGracePeriodSeconds: 0, imagePullSecrets: ($spec.imagePullSecrets // []),
        volumes: [$spec.volumes[] | select(.name == "bpvp-dev")],
        containers: [{name: $server.name, image: $server.image, command: ["sleep", "600"],
          volumeMounts: [$server.volumeMounts[] | select(.name == "bpvp-dev")]}]}}' > "$here/reader.json"
  kubectl -n "$ns" delete pod "$pod" --ignore-not-found >/dev/null
  kubectl -n "$ns" create -f "$here/reader.json" >/dev/null
  kubectl -n "$ns" wait pod "$pod" --for=condition=Ready --timeout=300s >/dev/null
  echo "$pod"
}

# Stops the role's servers, which move their players and save first
stop() {
  kubectl -n "$ns" scale fleet "$role" --replicas 0 >/dev/null
  kubectl -n "$ns" delete gameservers -l "betterpvp.net/role=$role" --timeout=200s >/dev/null
}

# The jars swapped into a server since it started, which it no longer runs as they are on disk
swapped() { in_pod "$1" sh -c "cat $swaps/swapped 2>/dev/null || true" </dev/null | sort -u; }

# Waits for a server that runs the fleet as it is now, and checks its plugins started
await() {
  local state= pod= log
  for _ in $(seq 150); do
    read -r state pod < <(servers | tail -n 1) || true
    case $state in
      Ready | Allocated) break ;;
      Unhealthy | Error)
        kubectl -n "$ns" logs "$pod" -c minecraft-server --tail 60 >&2 || true
        echo "FAIL: $pod is $state" >&2
        return 1
        ;;
    esac
    sleep 2
  done
  if [[ $state != Ready && $state != Allocated ]]; then
    [[ -z $pod ]] || kubectl -n "$ns" logs "$pod" -c minecraft-server --tail 60 >&2 || true
    echo "FAIL: no $role server came up in 5 minutes (${pod:-none was started})" >&2
    return 1
  fi
  # A server can report Ready with a plugin broken
  log=$(kubectl -n "$ns" logs "$pod" -c minecraft-server) || { echo "FAIL: can't read the log of $pod" >&2; return 1; }
  if grep -E "Error occurred while enabling (Core|Clans|Champions|Shops|Progression|Dungeons|Events|Store) |Could not load plugin.*/(core|clans|champions|shops|progression|dungeons|events|store)\.jar" <<<"$log" >&2; then
    echo "FAIL: a plugin did not start on $pod" >&2
    return 1
  fi
  grep -q "Reporting lifecycle to the Agones sidecar" <<<"$log" || { echo "FAIL: Core is not running on $pod" >&2; return 1; }
  echo "ok: $pod is $state"
}

# Puts the fleet back as it was before a push that failed
undo() {
  jq -c '{metadata: {annotations: {"betterpvp.net/dev-push": .metadata.annotations["betterpvp.net/dev-push"]}},
    spec: {template: {spec: {template: {spec: (.spec.template.spec.template.spec | {volumes, containers})}}}}}' \
    "$here/before.json" > "$here/undo.json"
  kubectl -n "$ns" patch fleet "$role" --type merge --patch-file "$here/undo.json" >/dev/null
  clean
  echo "$role is back on what it ran before this push" >&2 || true
}

# Removes the role's folders on the node except the one its fleet mounts
clean() {
  local keep
  keep=$(basename "$(mounted)")
  docker exec "$node" sh -c 'cd "$1" 2>/dev/null || exit 0; for d in *; do [ "$d" = "$2" ] || rm -rf "./$d"; done' _ "$root" "$keep"
}

case $command in
  digests)
    if [[ -n $on_demand && $(servers) != *@(Ready|Allocated)* ]]; then
      pods=
      trap 'kubectl -n "$ns" delete pod "bpvp-dev-$role" --ignore-not-found --wait=false >/dev/null' EXIT
      pod=$(reader)
    else
      pods=$(up)
      pod=$(tail -n 1 <<<"$pods")
    fi
    mkdir -p "$here/running"
    # The image's jars without those its entrypoint leaves out for the role
    # shellcheck disable=SC2016
    ours=$(in_pod "$pod" bash -c 'cd /opt/bpvp/plugins && shopt -s nullglob nocaseglob &&
      ls | grep -vxF "$(printf "%s\n" $(jq -r --arg r "$1" ".[\$r][]" ../roles.json))"' _ "$role" </dev/null |
      grep -xF "$(printf '%s\n' "${@:3}")")
    # shellcheck disable=SC2086
    in_pod "$pod" tar -C /opt/bpvp/plugins -cf - $ours </dev/null | tar -C "$here/running" -xf -
    java "$here/JarSync.java" digest "$here/running"
    [[ -z $(mounted) ]] || echo "pushed"
    for pod in $pods; do swapped "$pod"; done
    ;;
  push)
    label=$3
    # A push outlives the connection that started it, so it always ends on working jars. It clears up after itself.
    trap '' HUP INT TERM PIPE
    trap 'rm -rf "$here"' EXIT
    mkdir "$here/jars"
    java "$here/JarSync.java" join "$here/running" "$here/cut" "$here/jars"
    mv "$here/$agent" "$here/jars/"
    stamp=$(date +%Y%m%d%H%M%S)
    before=$(mounted)
    docker exec "$node" mkdir -p "$root/$stamp"
    # An earlier push stays under this one, so pushing one module keeps the others
    [[ -z $before ]] || docker exec "$node" cp -a "$before/." "$root/$stamp/"
    tar -C "$here/jars" --owner=0 --group=0 --mode=a+r -cf - . | docker exec -i "$node" tar -C "$root/$stamp" -xf -
    names=$(docker exec "$node" ls "$root/$stamp" | jq -Rnc --arg agent "$agent" '[inputs | select(endswith(".jar") and . != $agent)]')
    # A changed template makes a new server set, so Placement moves players over once the new server is up. On demand,
    # the old server stops first. The mounts cover the image's jars one by one, and the entrypoint copies them as if they
    # were its own.
    kubectl -n "$ns" get fleet "$role" -o json > "$here/before.json"
    [[ -z $on_demand ]] || stop
    jq -c --arg path "$root/$stamp" --arg label "$label" --argjson names "$names" \
      --arg agent "$agent" --arg swaps "$swaps" --arg on_demand "$on_demand" '
      .spec.template.spec.template.spec as $pod | {
        metadata: {annotations: {"betterpvp.net/dev-push": $label}},
        spec: ((if $on_demand == "" then {} else {replicas: 1} end) + {template: {spec: {template: {spec: {
          volumes: ([$pod.volumes[] | select(.name != "bpvp-dev")] + [{name: "bpvp-dev", hostPath: {path: $path, type: "Directory"}}]),
          containers: ($pod.containers | map(if .name == "minecraft-server" then
            .volumeMounts = ([.volumeMounts[] | select(.name != "bpvp-dev")]
              + [$names[] | {name: "bpvp-dev", mountPath: "/opt/bpvp/plugins/\(.)", subPath: ., readOnly: true}]
              + [{name: "bpvp-dev", mountPath: "/opt/bpvp/\($agent)", subPath: $agent, readOnly: true}])
            | .env |= map(if .name == "JAVA_OPTS" then
                .value = ((.value | split(" -javaagent:")[0]) + " -javaagent:/opt/bpvp/\($agent)=\($swaps)") else . end)
            else . end))
        }}}}})}' "$here/before.json" > "$here/patch.json"
    trap 'undo; rm -rf "$here"' EXIT
    kubectl -n "$ns" patch fleet "$role" --type merge --patch-file "$here/patch.json" >/dev/null
    echo "$role gets $(jq -r 'if . == [] then "no plugins" else join(", ") end' <<<"$names") from $label, waiting for its server" || true
    await
    trap 'rm -rf "$here"' EXIT
    clean
    ;;
  swap)
    pods=$(up)
    failed=
    for pod in $pods; do
      in_pod "$pod" test -d "$swaps" </dev/null || { echo "$pod has no hot swap agent, push to $role first" >&2; exit 1; }
      in_pod "$pod" sh -c "[ ! -e $swaps/request ] && [ ! -e $swaps/working ]" </dev/null ||
        { echo "$pod is still busy with an earlier swap" >&2; exit 1; }
      rm -rf "$here/jars"
      mkdir "$here/jars"
      java "$here/JarSync.java" join "$here/running" "$here/cut" "$here/jars"
      # A jar swapped before that matches its file again goes too, which takes that swap back
      for jar in $(swapped "$pod" | cut -d' ' -f2); do
        [[ -f $here/jars/$jar ]] || cp "$here/running/$jar" "$here/jars/"
      done
      jars=$(ls "$here/jars")
      [[ -n $jars ]] || continue
      in_pod "$pod" sh -c "rm -rf $swaps/result $swaps/sending && mkdir $swaps/sending" </dev/null
      tar -C "$here/jars" -cf - . | in_pod "$pod" tar -C "$swaps/sending" --no-same-owner -xf -
      printf 'swapped %s\n' $jars | in_pod "$pod" sh -c "cat >> $swaps/swapped"
      in_pod "$pod" mv "$swaps/sending" "$swaps/request" </dev/null
      result=$(in_pod "$pod" sh -c "for i in \$(seq 120); do [ -f $swaps/result ] && exec cat $swaps/result; sleep 0.25; done; echo FAIL: the agent did not answer in 30 seconds" </dev/null)
      echo "$pod $result"
      [[ $result == ok:* ]] || failed=1
    done
    [[ -z $failed ]]
    ;;
  reset)
    if [[ -z $(mounted) ]]; then
      echo "$role already runs the jars of its image"
      exit 0
    fi
    [[ -z $on_demand ]] || stop
    # fleet-sync applied the fleet as the chart has it. A running fleet keeps its replicas.
    kubectl -n "$ns" get fleet "$role" -o json | jq '.spec.replicas as $n
      | .metadata.annotations["kubectl.kubernetes.io/last-applied-configuration"] | fromjson | .spec.replicas = $n' > "$here/fleet.json"
    kubectl -n "$ns" apply -f "$here/fleet.json" >/dev/null
    kubectl -n "$ns" annotate fleet "$role" betterpvp.net/dev-push- >/dev/null
    if [[ -n $on_demand ]]; then
      echo "$role is back on its image and starts when it is needed"
    else
      echo "$role goes back to its image, waiting for its server"
      await
    fi
    clean
    ;;
  status)
    kubectl -n "$ns" get fleets -l app.kubernetes.io/managed-by=fleet-sync -o json | jq -r --arg agent "$agent" '.items[]
      | [.spec.template.spec.template.spec.containers[] | select(.name == "minecraft-server")][0] as $c
      | [$c.volumeMounts[] | select(.name == "bpvp-dev") | .subPath] as $sent
      | ($sent - [$agent] | if . == [] then "no plugins" else join(", ") end) as $jars
      | "\(.metadata.name): \($c.image | split(":") | last | .[0:9])"
        + (if $sent == [] then "" else " with \($jars) from \(.metadata.annotations["betterpvp.net/dev-push"] // "an unnamed push")" end)'
    ;;
  *)
    echo "unknown command $command" >&2
    exit 1
    ;;
esac
