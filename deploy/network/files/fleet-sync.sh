#!/usr/bin/env bash
# Copies each <role>-template Fleet that Shulker builds into the role's own Fleet, and deletes the Fleets of roles
# that are no longer in ROLES. Shulker resets the replicas of its own Fleets, so the servers run in the copies.
set -euo pipefail
ns=bpvp
fleets=/etc/fleet-sync/fleets.json

for role in $ROLES; do
  f=$(jq -c --arg r "$role" '.[$r]' "$fleets")
  # Shulker updates the template a moment after Argo CD applies its MinecraftServerFleet.
  template=
  for _ in $(seq 150); do
    if template=$(kubectl -n "$ns" get fleet "$role-template" -o json 2>/dev/null) &&
      [[ $(jq -r '.spec.template.spec.template.spec.containers[] | select(.name == "minecraft-server") | .image' <<<"$template") == "$IMAGE" ]]; then
      break
    fi
    template=
    sleep 2
  done
  [[ -n $template ]] || { echo "$role-template never got $IMAGE" >&2; exit 1; }

  # A running Fleet keeps its replicas, which its autoscaler, Placement or staff set.
  replicas=$(kubectl -n "$ns" get fleet "$role" -o jsonpath='{.spec.replicas}' 2>/dev/null || true)
  jq --arg role "$role" --argjson f "$f" --arg replicas "$replicas" --arg image "$IMAGE" \
    --argjson assetsMount '{"name": "assets-cache", "mountPath": "/assets-cache"}' '{
    apiVersion, kind,
    metadata: {name: $role, namespace: .metadata.namespace,
      labels: (.metadata.labels + {"betterpvp.net/role": $role, "app.kubernetes.io/managed-by": "fleet-sync"})},
    spec: (.spec
      | .replicas = (if $replicas == "" then $f.replicas else ($replicas | tonumber) end)
      | .template.metadata.labels["betterpvp.net/role"] = $role
      | .template.spec.counters = ($f.counters | map_values({count: 0, capacity: .}))
      | .template.spec.health = {disabled: false, initialDelaySeconds: 180, periodSeconds: 15, failureThreshold: 12}
      | .template.spec.template.spec.terminationGracePeriodSeconds = 180
      | .template.spec.template.spec.nodeSelector = ((.template.spec.template.spec.nodeSelector // {}) + {"betterpvp.net/game": "true"})
      | .template.spec.template.spec.containers |= map(if .name == "minecraft-server"
          then .stdin = true | .ports = ((.ports // []) + [{name: "metrics", containerPort: 9464}] | unique_by(.name))
            | .volumeMounts += [$assetsMount] | .env += [{name: "ASSETS_CACHE", value: $assetsMount.mountPath}]
          else . end)
      # Kubernetes takes about a second for every init container after the first. The server runs the script of the one
      # that Shulker adds, which copies the config files Shulker wrote, before its own.
      | (.template.spec.template.spec.initContainers[] | select(.name == "init-fs")) as $initFs
      | .template.spec.template.spec.initContainers |= map(select(.name != "init-fs"))
      | .template.spec.template.spec.containers |= map(if .name == "minecraft-server"
          then .command = ["bash", "-c", "bash \"$0\" && exec bpvp-server", $initFs.command[-1]]
            | (.env | map(.name)) as $names | .env = ($initFs.env | map(select(.name | IN($names[]) | not))) + .env
            | (.volumeMounts | map(.mountPath)) as $paths
            | .volumeMounts += ($initFs.volumeMounts | map(select(.mountPath | IN($paths[]) | not)))
          else . end)
      # Every server on a node shares the assets it downloaded. The kubelet makes the folder as root, and servers run as
      # user 1000, so a container gives it to them first.
      | .template.spec.template.spec.volumes += [{name: $assetsMount.name,
          hostPath: {path: "/var/lib/bpvp-assets", type: "DirectoryOrCreate"}}]
      | .template.spec.template.spec.initContainers += [{
          name: $assetsMount.name, image: $image, command: ["chown", "1000:1000", $assetsMount.mountPath],
          volumeMounts: [$assetsMount],
          securityContext: {runAsUser: 0, allowPrivilegeEscalation: false, readOnlyRootFilesystem: true,
            capabilities: {drop: ["ALL"], add: ["CHOWN"]}}}])
  }' <<<"$template" | kubectl apply -f -

  # Argo CD leaves an autoscaler's most to this, since Placement raises it while a rollout waits for a new server.
  most=$(jq -r --argjson cap "${BUFFER_MAX:-0}" '.buffer.maxReplicas // empty | if $cap > 0 and $cap < . then $cap else . end' <<<"$f")
  if [[ -n $most ]] && kubectl -n "$ns" get fleetautoscaler "$role" >/dev/null 2>&1; then
    kubectl -n "$ns" patch fleetautoscaler "$role" --type merge -p "{\"metadata\": {\"annotations\": {\"betterpvp.net/surge-from\": null}},
      \"spec\": {\"policy\": {\"buffer\": {\"maxReplicas\": $most}}}}" >/dev/null
  fi
done

# Likewise the proxies, which Placement adds one to while a rollout waits for a current proxy.
if kubectl -n "$ns" get proxyfleet proxy >/dev/null 2>&1; then
  kubectl -n "$ns" patch proxyfleet proxy --type merge -p "{\"metadata\": {\"annotations\": {\"betterpvp.net/surge-from\": null}},
    \"spec\": {\"replicas\": ${PROXY_REPLICAS:-2}}}" >/dev/null
fi

for fleet in $(kubectl -n "$ns" get fleets -l app.kubernetes.io/managed-by=fleet-sync -o jsonpath='{.items[*].metadata.name}'); do
  [[ " $ROLES " == *" $fleet "* ]] || kubectl -n "$ns" delete fleet "$fleet"
done
