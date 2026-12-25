#!/usr/bin/env bash
# Makes the map default-worlds.json names for a role the world Paper starts on, the one players are in while nothing
# else has placed them. Runs in the server folder.
#   default-world.sh <role> <default-worlds.json>
set -euo pipefail
shopt -s nullglob
role=${1:?usage: default-world.sh <role> <default-worlds.json>}
list=${2:?usage: default-world.sh <role> <default-worlds.json>}
level=$(jq -er --arg r "$role" '.[$r]' "$list") ||
  { echo "default-worlds.json has no world for role $role" >&2; exit 1; }

touch server.properties
set_property() {
  sed -i "/^$1=/d" server.properties
  echo "$1=$2" >> server.properties
}
set_property level-name "$level"
if [[ $level == void ]]; then
  set_property level-type 'minecraft:flat'
  set_property generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
fi

# A map in the older folder layout has its region folder at the top, and Paper converts it on the first start. It leaves
# files behind that are not Minecraft's own, such as Mapper's data points, so those go where the converted map will be.
map=worlds/$level
if [[ -d $map/region ]]; then
  converted=$map/dimensions/minecraft/overworld
  rm -rf "$map/dimensions"
  mkdir -p "$converted/data"
  for file in "$map"/*; do
    case ${file##*/} in
      region|entities|poi|data|DIM-1|DIM1|level.dat|level.dat_old|session.lock|uid.dat|paper-world.yml) ;;
      playerdata|stats|advancements|datapacks|dimensions) ;;
      *) mv "$file" "$converted/" ;;
    esac
  done
  if [[ -f $map/data/bpvp_map.dat ]]; then
    mv "$map/data/bpvp_map.dat" "$converted/data/"
  fi
fi
