#!/usr/bin/env bash
# Checks that a lane (lane.name in values.yaml) shares nothing with the main network but NATS, and that the main network
# renders no lane. Needs helm.
set -euo pipefail
cd "$(dirname "$0")"
render() { helm template network . -f values.yaml -f image.yaml "$@"; }
lane=(--set lane.name=clans-1 --set lane.port=25571 --set monitoring=false)

main=$(render)
! grep -nE 'bpvp-clans-1|_clans_1|nats\.bpvp|name: lane$' <<<"$main" || { echo "FAIL: the main network renders lane settings" >&2; exit 1; }

rendered=$(render "${lane[@]}")
# The namespace, NATS prefix, databases and NATS address of the main network
if grep -nE 'namespace: *"?bpvp"?$|value: bpvp$|prefix = "bpvp"|^ *ns=bpvp$|value: betterpvp$|/(betterpvp|ledger)\?|//nats:4222|port: 25565$|kind: (Cluster|Database)$' <<<"$rendered"; then
  echo "FAIL: the lane points at the main network" >&2
  exit 1
fi
for want in 'namespace: bpvp-clans-1$' 'prefix = "bpvp-clans-1"' '\.core\.nats\.prefix bpvp-clans-1$' 'value: betterpvp_clans_1$' \
  '/betterpvp_clans_1\?' '/ledger_clans_1\?' 'nats://nats\.bpvp:4222' 'port: 25571$' 'type: ClusterIP$' 'Address: "betterpvp\.net:25571"$'; do
  grep -qE "$want" <<<"$rendered" || { echo "FAIL: the lane has no $want" >&2; exit 1; }
done

refused() {
  local why=$1 out
  shift
  if out=$(render "${lane[@]}" "$@" 2>&1); then echo "FAIL: rendered a lane with $*" >&2; exit 1; fi
  grep -q "$why" <<<"$out" || { echo "FAIL: $* was refused for another reason: $out" >&2; exit 1; }
}
refused "postgres cluster" --set postgres=managed
refused "monitoring false" --set monitoring=true
refused "lane.port" --set lane.port=0
refused "not lowercase" --set lane.name=Clans_1
echo "ok: the main network has no lane, and a lane shares only NATS with it"
