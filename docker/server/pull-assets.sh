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

if [[ -z $cache || ! -w $cache ]]; then
  if [[ -n $cache ]]; then echo "Cannot write to $cache, downloading every asset" >&2; fi
  exec "$tool" pull "$server" --release "$release"
fi

assets=$(jq -r '.assets | to_entries[] | [.key, .value.type, .value.version] | @tsv' "$release")
one=$(mktemp)
trap 'rm -f "$one"' EXIT
downloaded=0
copied=0
while IFS=$'\t' read -r name type version; do
  [[ -n $name ]] || continue
  entry=$cache/${name//\//+}
  mkdir -p "$entry"
  # Held while downloading and copying. The kernel lets go of it when a server dies.
  exec 9> "$entry/lock"
  flock 9
  if [[ ! -f $entry/version || $(< "$entry/version") != "$version" ]]; then
    # The version is written last, so files of a download that was cut off are never taken for whole ones.
    rm -rf "$entry/version" "$entry/files"
    jq --arg name "$name" '.assets |= {($name): .[$name]}' "$release" > "$one"
    "$tool" pull "$entry/files" --release "$one" < /dev/null > /dev/null
    sync -f "$entry/files"
    echo "$version" > "$entry/version"
    downloaded=$((downloaded + 1))
  fi
  # Worlds and models are replaced whole, as the assets tool does. Structures share a folder.
  case $type in
    world) rm -rf "$server/worlds/$name" ;;
    model) rm -rf "$server/plugins/ModelEngine/blueprints/$name" ;;
  esac
  cp -r --reflink=auto "$entry/files/." "$server/"
  copied=$((copied + 1))
done <<< "$assets"
echo "Copied $copied assets from $cache, $downloaded of them downloaded now"
