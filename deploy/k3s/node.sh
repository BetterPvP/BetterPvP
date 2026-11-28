#!/usr/bin/env bash
# Makes this machine a node of the production k3s cluster. Run it as root. See deploy/NODES.md.
#
#   node.sh init                                       the first machine: control plane and core node
#   node.sh join <core|game|all> <server url> <token>  any other machine
#   node.sh join <core|all> <server url> <token> --control-plane
#
# core nodes run the services, NATS, Postgres and the proxies. game nodes run the Paper servers. all is both.
set -euo pipefail

K3S_VERSION=${K3S_VERSION:-v1.34.13+k3s1}
SCRIPT_URL=${SCRIPT_URL:-https://raw.githubusercontent.com/BetterPvP/BetterPvP/network/preview/deploy/k3s/node.sh}
# Agones gameservers.minPort to maxPort, from values/nodes/agones.yaml.
GAME_PORTS=${GAME_PORTS:-7000-8000}
PROXY_PORT=${PROXY_PORT:-25565}
NODE_IP=${NODE_IP:-}
TRUSTED_SOURCES=${TRUSTED_SOURCES:-}
CLOUD_PROVIDER=${CLOUD_PROVIDER:-}
POD_CIDR=10.42.0.0/16
SERVICE_CIDR=10.43.0.0/16

usage() {
  cat >&2 <<EOT
node.sh init
node.sh join <core|game|all> <server url> <token> [--control-plane]
EOT
  exit 1
}
die() { echo "$*" >&2; exit 1; }

[[ $(id -u) == 0 ]] || die "run node.sh as root"
mode=${1:-}
case $mode in
  init) pool=core; control_plane=1; first=1 ;;
  join)
    pool=${2:-}; server=${3:-}; token=${4:-}
    [[ $pool =~ ^(core|game|all)$ && -n $server && -n $token ]] || usage
    control_plane=0; first=0
    if [[ ${5:-} == --control-plane ]]; then
      [[ $pool != game ]] || die "a control plane node must be core or all"
      control_plane=1
    fi
    ;;
  *) usage ;;
esac

labels=()
[[ $pool == core || $pool == all ]] && labels+=(betterpvp.net/core=true)
[[ $pool == game || $pool == all ]] && labels+=(betterpvp.net/game=true)
has_core() { [[ $pool == core || $pool == all ]]; }
has_game() { [[ $pool == game || $pool == all ]]; }

step() { echo; echo "== $*"; }

step "Packages"
if command -v dnf >/dev/null; then
  pkgs=(curl)
  has_core && pkgs+=(iscsi-initiator-utils)
  dnf install -y -q "${pkgs[@]}"
elif command -v apt-get >/dev/null; then
  pkgs=(curl)
  has_core && pkgs+=(open-iscsi)
  apt-get update -qq
  DEBIAN_FRONTEND=noninteractive apt-get install -y -qq "${pkgs[@]}"
else
  die "no dnf or apt-get on this machine"
fi
# Longhorn attaches volumes over iSCSI on core nodes.
has_core && systemctl enable --now iscsid >/dev/null

step "Firewall"
# Ports other nodes reach this one on: kubelet, WireGuard between nodes, game server host ports and MetalLB.
cluster_ports=(10250/tcp 51820/udp)
((control_plane)) && cluster_ports+=(6443/tcp 2379-2380/tcp)
has_game && cluster_ports+=("$GAME_PORTS/tcp" "$GAME_PORTS/udp")
has_core && cluster_ports+=(7946/tcp 7946/udp)
public_ports=()
has_core && public_ports+=("$PROXY_PORT/tcp")
# A provider's load balancer sends players to the proxies' node port.
has_core && [[ $CLOUD_PROVIDER == external ]] && public_ports+=(30000-32767/tcp)
IFS=, read -ra sources <<<"$TRUSTED_SOURCES"

if systemctl is-active -q firewalld 2>/dev/null; then
  firewall-cmd -q --permanent --zone=trusted --add-source="$POD_CIDR"
  firewall-cmd -q --permanent --zone=trusted --add-source="$SERVICE_CIDR"
  if ((${#sources[@]})); then
    firewall-cmd --permanent --get-zones | tr ' ' '\n' | grep -qx bpvp-nodes || firewall-cmd -q --permanent --new-zone=bpvp-nodes
    for src in "${sources[@]}"; do firewall-cmd -q --permanent --zone=bpvp-nodes --add-source="$src"; done
    for port in "${cluster_ports[@]}"; do firewall-cmd -q --permanent --zone=bpvp-nodes --add-port="$port"; done
  else
    for port in "${cluster_ports[@]}"; do firewall-cmd -q --permanent --add-port="$port"; done
  fi
  for port in "${public_ports[@]}"; do firewall-cmd -q --permanent --add-port="$port"; done
  firewall-cmd -q --reload
  echo "firewalld updated"
elif command -v ufw >/dev/null && ufw status | grep -q '^Status: active'; then
  ufw allow from "$POD_CIDR" >/dev/null
  ufw allow from "$SERVICE_CIDR" >/dev/null
  for port in "${cluster_ports[@]}"; do
    range=${port%/*}; proto=${port#*/}
    if ((${#sources[@]})); then
      for src in "${sources[@]}"; do ufw allow proto "$proto" from "$src" to any port "${range/-/:}" >/dev/null; done
    else
      ufw allow "${range/-/:}/$proto" >/dev/null
    fi
  done
  for port in "${public_ports[@]}"; do ufw allow "$port" >/dev/null; done
  echo "ufw updated"
else
  echo "no firewalld or ufw is running here"
fi

step "k3s $K3S_VERSION"
args=(--node-label "${labels[0]}")
((${#labels[@]} > 1)) && args+=(--node-label "${labels[1]}")
[[ -n $NODE_IP ]] && args+=(--node-ip "$NODE_IP" --node-external-ip "$NODE_IP")
if ((control_plane)); then
  # Every control plane node needs the same settings.
  args+=(--disable=traefik --disable=servicelb --disable=local-storage --flannel-backend=wireguard-native)
  [[ $CLOUD_PROVIDER == external ]] && args+=(--disable-cloud-controller)
  if ((first)); then
    command=(server --cluster-init)
  else
    command=(server --server "$server")
  fi
else
  command=(agent --server "$server")
fi
[[ $CLOUD_PROVIDER == external ]] && args+=(--kubelet-arg=cloud-provider=external)

export INSTALL_K3S_VERSION=$K3S_VERSION
((first)) || export K3S_TOKEN=$token
curl -sfL https://get.k3s.io | sh -s - "${command[@]}" "${args[@]}"

step "Ports to open at the provider"
echo "Between nodes: ${cluster_ports[*]}"
((${#public_ports[@]})) && echo "To players: ${public_ports[*]}"

if ((first)); then
  ip=${NODE_IP:-$(ip -4 route get 1.1.1.1 | awk '{for (i = 1; i < NF; i++) if ($i == "src") print $(i + 1)}')}
  echo
  echo "Cluster token, save it with the team's secrets:"
  cat /var/lib/rancher/k3s/server/token
  echo
  echo "Add a node with:"
  echo "  curl -sfL $SCRIPT_URL | sudo bash -s -- join <core|game|all> https://$ip:6443 <token>"
  echo
  echo "kubeconfig for deploy/up.sh: /etc/rancher/k3s/k3s.yaml, with 127.0.0.1 replaced by $ip"
fi
