#!/usr/bin/env bash
# Gathers everything the server image holds into one build context.
#   docker/server/stage.sh <context-dir>
# Run from the repository root after ./gradlew shadowJar.
#
# PLUGIN_STORE_BUCKET is the bucket whose plugins/<sha256>/<file> holds the third-party and paid jars, read with the
# usual AWS credentials. PLUGIN_DIR is a local folder of jars to use instead, matched by sha256 and only read.
# A plugins.json entry with a url is downloaded from there, and the store is only read when that fails.
# REPO_BRAUW_READ_USER and REPO_BRAUW_READ_PASSWORD are a login for our private Maven repository, which holds Golem.
# With ASSETS_BUCKET, ASSETS_AWS_ACCESS_KEY_ID, ASSETS_AWS_SECRET_ACCESS_KEY and ASSETS_RESTIC_PASSWORD set, the image
# also pins the newest build assets in a release manifest.
set -euo pipefail
out=${1:?usage: stage.sh <context-dir>}
here=$(cd "$(dirname "$0")" && pwd)
list=${PLUGINS_LIST:-docker/server/plugins.json}
jars=${JARS_DIR:-build/clans}
skip=" compatability "
assets_version=${ASSETS_VERSION:-v1.2.0}

rm -rf "$out"
mkdir -p "$out/bpvp/plugins"
cp "$here/Dockerfile" "$here/entrypoint.sh" "$out/"
cp "$here/roles.json" "$here/models.json" "$here/worlds.json" "$here/role-assets.sh" "$here/pull-assets.sh" "$here/used-models.sh" "$here/split-models.sh" \
  "$here/default-worlds.json" "$here/default-world.sh" "$here/mob-files.sh" "$out/bpvp/"

# MythicMobs' files are private. Its data folder is what a server saved about its players.
mobs=${MOB_FILES_DIR:-private/plugins/MythicMobs}
if [[ -d $mobs ]]; then
  cp -r "$mobs" "$out/bpvp/mob-files"
  rm -rf "$out/bpvp/mob-files/data"
else
  echo "no mob files in $mobs, so servers of this image have only MythicMobs' own examples" >&2
fi

found=0
for jar in "$jars"/*.jar; do
  [[ -f $jar ]] || continue
  name=$(basename "$jar" .jar)
  [[ $skip == *" $name "* ]] && continue
  cp "$jar" "$out/bpvp/plugins/"
  found=$((found + 1))
done
(( found > 0 )) || { echo "no BetterPvP jars in $jars, run ./gradlew shadowJar first" >&2; exit 1; }

# Copies the jar in PLUGIN_DIR with <sha256>, by its own name first, to <dest>.
local_copy() {
  local sha=$1 file=$2 dest=$3 candidate
  for candidate in "$PLUGIN_DIR/$file" "$PLUGIN_DIR"/*.jar; do
    [[ -f $candidate ]] || continue
    if [[ $(sha256sum "$candidate" | cut -d' ' -f1) == "$sha" ]]; then
      cp "$candidate" "$dest"
      return 0
    fi
  done
  return 1
}

# Downloads <url> to <dest> and checks it has <sha256>.
download() {
  local url=$1 sha=$2 dest=$3 login=""
  # Only our private repository gets the login. It goes through a config file, so no process list shows it
  if [[ $url == https://repo.brauw.dev/golem/* ]]; then
    login="${REPO_BRAUW_READ_USER:-}:${REPO_BRAUW_READ_PASSWORD:-}"
    login=${login//\\/\\\\}
    login="user = \"${login//\"/\\\"}\""
  fi
  curl -fsSL -K <(echo "$login") --retry 3 --retry-delay 2 --connect-timeout 20 --max-time 300 -o "$dest" "$url" || return 1
  if ! echo "$sha  $dest" | sha256sum -c --status -; then
    echo "$url does not match its sha256" >&2
    return 1
  fi
}

# Fetches a pinned jar to <dest>: PLUGIN_DIR first, then its url, then the store. S3 charges for every download, so the
# store is for the jars that have no url and for a url that fails. The sha256 must match wherever the jar came from.
fetch() {
  local entry=$1 dest=$2 file sha url
  file=$(jq -r .file <<<"$entry")
  sha=$(jq -r .sha256 <<<"$entry")
  url=$(jq -r '.url // empty' <<<"$entry")
  if [[ -n ${PLUGIN_DIR:-} ]] && local_copy "$sha" "$file" "$dest"; then
    :
  elif [[ -n $url ]] && download "$url" "$sha" "$dest"; then
    :
  elif [[ -n ${PLUGIN_STORE_BUCKET:-} ]] && aws s3 cp --quiet "s3://$PLUGIN_STORE_BUCKET/plugins/$sha/$file" "$dest" 2>/dev/null; then
    :
  else
    echo "$file has no working url and is in neither PLUGIN_DIR (${PLUGIN_DIR:-unset}) nor the plugin store (${PLUGIN_STORE_BUCKET:-unset})" >&2
    return 1
  fi
  if ! echo "$sha  $dest" | sha256sum -c --quiet -; then
    echo "$file does not match the sha256 in $list" >&2
    return 1
  fi
}

fetch "$(jq -c .server "$list")" "$out/bpvp/paper.jar"
while IFS= read -r entry; do
  fetch "$entry" "$out/bpvp/plugins/$(jq -r .file <<<"$entry")"
done < <(jq -c '(.plugins // [])[]' "$list")

# The assets tool, and a release manifest of the newest assets when the build-assets bucket is configured.
if [[ -n ${ASSETS_BUCKET:-} ]]; then
  export AWS_ACCESS_KEY_ID=$ASSETS_AWS_ACCESS_KEY_ID AWS_SECRET_ACCESS_KEY=$ASSETS_AWS_SECRET_ACCESS_KEY
  aws s3 cp --quiet "s3://$ASSETS_BUCKET/tools/assets/$assets_version/assets" "$out/bpvp/assets"
  chmod +x "$out/bpvp/assets"
  BUCKET=$ASSETS_BUCKET RESTIC_PASSWORD=$ASSETS_RESTIC_PASSWORD ASSETS_READ_ONLY=1 \
    "$out/bpvp/assets" release > "$out/bpvp/assets-release.json"
  "$here/role-assets.sh" --check "$here/models.json" "$here/worlds.json" < "$out/bpvp/assets-release.json"
fi

ls -1 "$out/bpvp/plugins"
