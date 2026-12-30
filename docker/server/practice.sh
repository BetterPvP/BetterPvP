#!/usr/bin/env bash
# Starts a server image once for practice and builds a second image that starts faster.
#   docker/server/practice.sh <image> <new image>
# The new image also holds the libraries plugins download at a start, and what Java learned about loading Paper. It is
# then started with no internet, to show that nothing it needs is downloaded.
set -euo pipefail
usage='usage: practice.sh <image> <new image>'
image=${1:?$usage}
finished=${2:?$usage}
work=$(mktemp -d)
name=bpvp-practice-$$
# The collector and the headers must be the ones servers run with, or Java ignores the cache
java_opts="-Xmx2g -XX:+UseG1GC -XX:+UseCompactObjectHeaders"

cleanup() {
  docker rm -f "$name" "$name-db" >/dev/null 2>&1 || true
  docker network rm "$name" "$name-offline" >/dev/null 2>&1 || true
  docker volume rm "$name" >/dev/null 2>&1 || true
  rm -rf "$work"
}
trap cleanup EXIT

# Starts <image> on <network> and waits until Paper is up.
start() {
  docker run -d --name "$name" --network "$2" -v "$name:/practice" -e BPVP_ROLE=all -e BPVP_SERVER_NAME=practice \
    -e BPVP_DB_HOST="$name-db" -e BPVP_DB_NAME=postgres -e BPVP_DB_USER=postgres -e BPVP_DB_PASSWORD=practice \
    -e JAVA_OPTS="$java_opts $3" "$1" >/dev/null
  for _ in $(seq 150); do
    docker logs "$name" > "$work/start.log" 2>&1
    if grep -o 'Done ([^)]*)' "$work/start.log"; then
      # Paper goes on without a plugin that fails, for example over a library that didn't download
      if ! grep -E "Could not load ('|plugin)|Error (loading|initializing) plugin|Error occurred while enabling" "$work/start.log"; then return; fi
      break
    fi
    [[ $(docker inspect -f '{{.State.Running}}' "$name") == true ]] || break
    sleep 2
  done
  tail -80 "$work/start.log"
  echo "$1 did not start with every plugin" >&2
  exit 1
}

docker network create "$name" >/dev/null
docker network create --internal "$name-offline" >/dev/null
docker volume create "$name" >/dev/null
docker run --rm -u 0 --entrypoint chown -v "$name:/practice" "$image" 1000:1000 /practice
docker run -d --name "$name-db" --network "$name" -e POSTGRES_PASSWORD=practice postgres:17-alpine >/dev/null
docker network connect "$name-offline" "$name-db"
timeout 60 bash -c "until docker exec $name-db pg_isready -q -h 127.0.0.1 -U postgres; do sleep 1; done"

start "$image" "$name" "-XX:AOTMode=record -XX:AOTConfiguration=/practice/startup.config"
# Java writes down what it learned once Paper has stopped
docker stop -t 180 "$name" >/dev/null
docker cp -q "$name:/data/libraries" "$work/libraries"
docker rm "$name" >/dev/null

# One of Paper's linked call sites makes an object too large to store, so those are left out
docker run --rm -v "$name:/practice" --entrypoint bash "$image" -c "java $java_opts -XX:AOTMode=create \
  -XX:AOTConfiguration=/practice/startup.config -XX:AOTCache=/practice/startup.aot \
  -XX:+UnlockDiagnosticVMOptions -XX:-AOTInvokeDynamicLinking -cp \"\$(< /opt/bpvp/paper/classpath)\"" > "$work/create.log" 2>&1 ||
  { tail -40 "$work/create.log"; echo "Java could not make the startup cache" >&2; exit 1; }
docker create --name "$name" -v "$name:/practice" "$image" >/dev/null
docker cp -q "$name:/practice/startup.aot" "$work/startup.aot"
docker rm "$name" >/dev/null

printf 'FROM %s\nCOPY --chown=0:0 --chmod=a+rX . /opt/bpvp/\n' "$image" > "$work/Dockerfile"
printf '*.log\nDockerfile\n.dockerignore\n' > "$work/.dockerignore"
docker build -q -t "$finished" "$work" >/dev/null

# AOTMode=on makes Java stop when it can't use the cache
start "$finished" "$name-offline" "-XX:AOTMode=on -XX:AOTCache=/opt/bpvp/startup.aot"
echo "$finished starts with no internet and uses its startup cache"
