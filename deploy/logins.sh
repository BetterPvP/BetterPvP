#!/usr/bin/env bash
# Prints how to sign in to Argo CD, Grafana, Headlamp and the files page. They are on the box's 127.0.0.1, and all but the
# files page on its NetBird address too, see deploy/README.md.
set -euo pipefail
secret() { kubectl -n "$1" get secret "$2" -o jsonpath="{.data.$3}" 2>/dev/null | base64 -d; }
netbird=$(ip -4 -o addr show dev "${NETBIRD_INTERFACE-wt0}" 2>/dev/null | awk 'NR == 1 { split($4, a, "/"); print a[1] }' || true)

echo "Argo CD   http://localhost:${ARGOCD_PORT:-8080}"
echo "  user admin, password $(secret argocd argocd-initial-admin-secret password)"
echo "Grafana   http://localhost:${GRAFANA_PORT:-3300}"
echo "  user admin, password $(secret monitoring grafana-admin admin-password)"
echo "Headlamp  http://localhost:${HEADLAMP_PORT:-4466}"
echo "  token $(secret monitoring headlamp-token token)"
echo "Files     http://localhost:${FILES_PORT:-4477}"
echo "  no login, the port-forward is the way in"
if [[ -n $netbird ]]; then
  echo "Over NetBird, Argo CD, Grafana and Headlamp are on http://$netbird with the same ports"
fi
