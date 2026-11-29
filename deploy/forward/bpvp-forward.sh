#!/usr/bin/env bash
# Forwards 127.0.0.1:<port> to a Service and exits once the forward stops answering, so systemd starts it again.
#   bpvp-forward <namespace> <service> <local port> <service port>
set -u
ns=$1 service=$2 port=$3 target=$4
kubectl -n "$ns" port-forward --address 127.0.0.1 "svc/$service" "$port:$target" &
pid=$!
trap 'kill $pid 2>/dev/null' EXIT
sleep 10
while kill -0 "$pid" 2>/dev/null; do
  # Any HTTP answer will do. 000 is no answer, which a forward to a pod that went away gives.
  [[ $(curl -s -o /dev/null --max-time 5 -w '%{http_code}' "http://127.0.0.1:$port/") == 000 ]] && exit 1
  sleep 30
done
exit 1
