#!/usr/bin/env bash
# Gives each model plugin its models, after the assets are pulled into plugins/ModelEngine/blueprints.
#   split-models.sh <server folder>
# Golem reads all of them, from models/. ModelEngine only draws MythicMobs' mobs, so it gets the models that MythicMobs'
# files name, and none on a server without either plugin. They are links to the same files, so they take no space twice.
#   split-models.sh --undo <server folder>
# Puts them back where the assets are pulled to, so a server that starts again finds what it already has.
set -euo pipefail
shopt -s nullglob nocaseglob
usage='usage: split-models.sh [--undo] <server folder>'
undo=false
if [[ ${1:-} == --undo ]]; then undo=true; shift; fi
cd "${1:?$usage}"
blueprints=plugins/ModelEngine/blueprints

if $undo; then
  if [[ -d models ]]; then
    # What was added or replaced in ModelEngine's folder since then is newer
    if [[ -d $blueprints ]]; then cp -rlf "$blueprints/." models/; fi
    rm -rf "$blueprints"
    mkdir -p "$(dirname "$blueprints")"
    mv models "$blueprints"
  fi
  exit 0
fi

mkdir -p "$blueprints" plugins/Golem
rm -rf models
mv "$blueprints" models
ln -sfn ../../models plugins/Golem/models

modelengine=(plugins/ModelEngine*.jar)
mythicmobs=(plugins/MythicMobs*.jar)
[[ ${#modelengine[@]} -gt 0 && ${#mythicmobs[@]} -gt 0 ]] || exit 0
mkdir -p "$blueprints" plugins/MythicMobs
named=$(mktemp)
trap 'rm -f "$named"' EXIT
# Names have no case in either plugin. A word that ends in _ is the start of a name that MythicMobs completes, as in
# wave_<caster.var.number>.
find plugins/MythicMobs -path plugins/MythicMobs/data -prune -o -type f -name '*.y*ml' -exec grep -hv '^[[:space:]]*#' {} + |
  tr -cs '[:alnum:]_-' '\n' | tr '[:upper:]' '[:lower:]' | sort -u > "$named" || true
(cd models && find . -type f -iname '*.bbmodel') |
  awk 'NR == FNR { if (/._$/) starts[$0]; else named[$0]; next }
    { name = tolower($0); sub(/.*\//, "", name); sub(/\.bbmodel$/, "", name) }
    name in named { print; next }
    { for (start in starts) if (index(name, start) == 1) { print; next } }' "$named" - |
  while IFS= read -r file; do
    mkdir -p "$blueprints/$(dirname "$file")"
    ln -f "models/$file" "$blueprints/$file"
  done
echo "ModelEngine loads $(find "$blueprints" -type f | wc -l) of $(find models -type f -iname '*.bbmodel' | wc -l) models"
