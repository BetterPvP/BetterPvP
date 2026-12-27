#!/usr/bin/env bash
# Pulls the assets of a release manifest into a server folder. With a cache folder, which every server on the machine
# mounts, an asset is downloaded into it once and each server copies it from there.
#   pull-assets.sh <assets tool> <release.json> <server folder> [cache folder]
#
# The cache has a folder per asset with its files, the version they are, and a lock. It holds one version of an asset,
# so it never grows past the size of the assets the machine's servers use.
set -euo pipefail
usage='usage: pull-assets.sh <assets tool> <release.json> <server folder> [cache folder]'
tool=${1:?$usage}
release=${2:?$usage}
server=${3:?$usage}
cache=${4:-}

# In order of name, so an asset in another one's folder comes after it. Replacing the outer folder removes the inner one.
assets=$(jq -r '.assets | to_entries | sort_by(.key)[] | [.key, .value.type, .value.version] | @tsv' "$release")

# What a start that was cut off left behind, or an image that linked Golem's folder to it
rm -rf "$server/plugins/ModelEngine"
if [[ -L $server/plugins/Golem/models ]]; then rm "$server/plugins/Golem/models"; fi

# Models are replaced whole, so a file that left an asset doesn't stay
while IFS=$'\t' read -r name type _; do
  if [[ $type == model ]]; then rm -rf "$server/plugins/Golem/models/$name"; fi
done <<< "$assets"

# Golem reads its models from its own folder, and the assets tool only knows this one
take_models() {
  local pulled=$server/plugins/ModelEngine
  [[ -d $pulled/blueprints ]] || return 0
  mkdir -p "$server/plugins/Golem/models"
  cp -r --reflink=auto "$pulled/blueprints/." "$server/plugins/Golem/models/"
  rm -rf "$pulled"
}

if [[ -z $cache || ! -w $cache ]]; then
  if [[ -n $cache ]]; then echo "Cannot write to $cache, downloading every asset" >&2; fi
  "$tool" pull "$server" --release "$release"
  take_models
  exit
fi

one=$(mktemp)
trap 'rm -f "$one"' EXIT

# Copies one asset out of the cache, downloading it first when the cache lacks this version. Fails when the cache can't be
# used. A subshell, so the lock goes with it.
from_cache() (
  name=$1 version=$2 entry=$cache/${1//\//+}
  mkdir -p "$entry" || exit 1
  # Held while downloading and copying. The kernel lets go of it when a server dies. Agones gives a server about 6 minutes
  # to start, so it doesn't wait long for one that is stuck.
  exec 9> "$entry/lock"
  flock -w 120 9 || exit 1
  if [[ ! -f $entry/version || $(< "$entry/version") != "$version" ]]; then
    # The version is written last, so files of a download that was cut off are never taken for whole ones.
    rm -rf "$entry/version" "$entry/files" &&
      "$tool" pull "$entry/files" --release "$one" < /dev/null > /dev/null &&
      sync -f "$entry/files" &&
      echo "$version" > "$entry/version" || exit 1
    echo "Downloaded $name version $version into $cache"
  fi
  cp -r --reflink=auto "$entry/files/." "$server/"
)

while IFS=$'\t' read -r name type version; do
  [[ -n $name ]] || continue
  jq --arg name "$name" '.assets |= {($name): .[$name]}' "$release" > "$one"
  # Worlds are replaced whole too. Structures share a folder.
  if [[ $type == world ]]; then rm -rf "$server/worlds/$name"; fi
  if ! from_cache "$name" "$version"; then
    echo "Cannot use $cache for $name, downloading it for this server alone" >&2
    "$tool" pull "$server" --release "$one" < /dev/null
  fi
done <<< "$assets"
take_models
echo "Every asset is in place"
