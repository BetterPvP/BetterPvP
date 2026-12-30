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
# Ends the last line, so what is added after it is a line of its own
sed -i '$a\' server.properties
set_property() {
  sed -i "/^$1=/d" server.properties
  echo "$1=$2" >> server.properties
}
set_property level-name "$level"
if [[ $level == void ]]; then
  set_property level-type 'minecraft:flat'
  set_property generator-settings '{"layers":[],"biome":"minecraft:the_void"}'
fi

map=worlds/$level

# The game loads datapacks only from the world it starts on, and doesn't start at all when one is in a format it no longer
# reads. Published maps can carry an old one from the tool that made them. 'world' is a server's own, not a published map.
if [[ $level != world ]]; then
  rm -rf "$map/datapacks"
fi

# Paper loads the chunks around the middle of a new world to pick its spawn, about half a second. This file already holds
# the spawn it picks in the void. Paper makes the rest of the world, so every server still gets a seed of its own.
if [[ $level == void && ! -e $map ]]; then
  mkdir -p "$map/dimensions/minecraft/overworld/data/paper"
  cp "$(dirname "$0")/void-spawn.dat" "$map/dimensions/minecraft/overworld/data/paper/level_overrides.dat"
fi

# A map in the older folder layout has its region folder at the top, and Paper converts it on the first start. It leaves
# files behind that are not Minecraft's own, such as its datapoints, so those are copied to where the converted map
# will be. The old region folder is still there after a conversion that was cut short, which then starts over.
if [[ -d $map/region ]]; then
  converted=$map/dimensions/minecraft/overworld
  rm -rf "$map"/dimensions/minecraft/{overworld,the_nether,the_end}
  mkdir -p "$converted/data"
  for file in "$map"/*; do
    case ${file##*/} in
      region|entities|poi|data|DIM-1|DIM1|level.dat|level.dat_old|session.lock|uid.dat|paper-world.yml) ;;
      playerdata|stats|advancements|datapacks|dimensions) ;;
      *) cp -r "$file" "$converted/" ;;
    esac
  done
  if [[ -f $map/data/bpvp_map.dat ]]; then
    cp "$map/data/bpvp_map.dat" "$converted/data/"
  fi
fi
