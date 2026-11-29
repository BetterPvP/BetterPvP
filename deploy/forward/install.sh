#!/usr/bin/env bash
# Keeps Argo CD, Grafana, Headlamp and the files page on fixed ports on 127.0.0.1, through boots and pod restarts. Run as root on the
# box, with kubectl pointing at its cluster. deploy/up.sh runs it.
set -euo pipefail
cd "$(dirname "$0")"
ARGOCD_PORT=${ARGOCD_PORT:-8080}
GRAFANA_PORT=${GRAFANA_PORT:-3300}
HEADLAMP_PORT=${HEADLAMP_PORT:-4466}
FILES_PORT=${FILES_PORT:-4477}

install -d -m 700 /etc/bpvp
kubectl config view --raw --minify > /etc/bpvp/kubeconfig
chmod 600 /etc/bpvp/kubeconfig
install -D -m 755 bpvp-forward.sh /usr/local/lib/bpvp/bpvp-forward
install -m 644 bpvp-forward@.service /etc/systemd/system/bpvp-forward@.service

forward() {
  printf 'NAMESPACE=%s\nSERVICE=%s\nPORT=%s\nTARGET_PORT=%s\n' "$2" "$3" "$4" "$5" > "/etc/bpvp/forward-$1.env"
}
forward argocd argocd argocd-server "$ARGOCD_PORT" 80
forward grafana monitoring monitoring-grafana "$GRAFANA_PORT" 80
forward headlamp monitoring headlamp "$HEADLAMP_PORT" 80
forward files bpvp files-service "$FILES_PORT" 80

# Forwards started by hand before these units hold the same ports.
for unit in bpvp-grafana-forward bpvp-headlamp-forward; do
  systemctl stop "$unit" 2>/dev/null || true
done
systemctl daemon-reload
for name in argocd grafana headlamp files; do
  systemctl enable "bpvp-forward@$name" >/dev/null 2>&1
  systemctl restart "bpvp-forward@$name"
done
echo "Argo CD on 127.0.0.1:$ARGOCD_PORT, Grafana on 127.0.0.1:$GRAFANA_PORT, Headlamp on 127.0.0.1:$HEADLAMP_PORT, files on 127.0.0.1:$FILES_PORT"
