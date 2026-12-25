#!/usr/bin/env bash
# Puts the image's MythicMobs files in a server folder, when the server runs MythicMobs.
#   mob-files.sh <mob files> <server folder>
# What the server saved in MythicMobs' data folder stays, and so do the spawners made in game.
set -euo pipefail
shopt -s nullglob nocaseglob
usage='usage: mob-files.sh <mob files> <server folder>'
files=${1:?$usage}
plugins=${2:?$usage}/plugins

jars=("$plugins"/MythicMobs*.jar)
[[ ${#jars[@]} -gt 0 && -d $files ]] || exit 0

# Everything else is replaced, so a mob that was removed or renamed doesn't stay behind from a previous start.
mkdir -p "$plugins/MythicMobs"
find "$plugins/MythicMobs" -mindepth 1 -maxdepth 1 ! -iname data ! -iname spawners -exec rm -rf {} +
cp -r "$files/." "$plugins/MythicMobs/"
