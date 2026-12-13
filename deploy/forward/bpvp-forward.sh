#!/usr/bin/env bash
# Forwards <local port> on 127.0.0.1 to a Service, and on the address of a NetBird interface too when one is given and up.
# Exits once the forward stops answering or the interface's address changes, so systemd starts it again.
#   bpvp-forward <namespace> <service> <local port> <service port> [NetBird interface]
set -u
ns=$1 service=$2 port=$3 target=$4 interface=${5:-}

# The interface's IPv4 address. Nothing while it is down or has none, such as at boot before NetBird has connected.
interface_address() {
  [[ -n $interface ]] && ip -4 -o addr show dev "$interface" 2>/dev/null | awk 'NR == 1 { split($4, a, "/"); print a[1] }'
}

netbird=$(interface_address)
addresses=127.0.0.1${netbird:+,$netbird}
kubectl -n "$ns" port-forward --address "$addresses" "svc/$service" "$port:$target" &
pid=$!
trap 'kill $pid 2>/dev/null' EXIT
sleep 10
while kill -0 "$pid" 2>/dev/null; do
  # NetBird came up, went down or got another address since the forward started.
  [[ $(interface_address) == "$netbird" ]] || exit 1
  for address in ${addresses//,/ }; do
    # Any HTTP answer will do. 000 is no answer, which a forward to a pod that went away gives.
    [[ $(curl -s -o /dev/null --max-time 5 -w '%{http_code}' "http://$address:$port/") == 000 ]] && exit 1
  done
  sleep 30
done
exit 1
