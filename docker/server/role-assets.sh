#!/usr/bin/env bash
# Filters an assets release manifest (stdin) down to what one role needs: every structure, the models models.json lists
# under "shared" or the role, and the worlds worlds.json lists for the role. Role all gets every world, and the models
# of every role. Role build gets every model, since builders can place any of them.
#   role-assets.sh <role> <models.json> <worlds.json> < release.json
# Models and worlds listed for the role that the release does not have are named on stderr.
#   role-assets.sh --check <models.json> <worlds.json> < release.json
#
# --check fails when a list names an asset the release does not have, and prints the models and worlds no role loads.
set -euo pipefail
usage='usage: role-assets.sh <role|--check> <models.json> <worlds.json>'
role=${1:?$usage}
models=${2:?$usage}
worlds=${3:?$usage}

if [[ $role == --check ]]; then
  jq -r --slurpfile models "$models" --slurpfile worlds "$worlds" '
    def published($type): [.assets | to_entries[] | select(.value.type == $type) | .key];
    ([$models[0][][]] | unique) as $listedModels
    | ([$worlds[0][][]] | unique) as $listedWorlds
    | published("model") as $publishedModels
    | published("world") as $publishedWorlds
    | if $listedModels - $publishedModels != [] then
        error("models.json lists models that are not published: " + ($listedModels - $publishedModels | join(", ")))
      elif $listedWorlds - $publishedWorlds != [] then
        error("worlds.json lists worlds that are not published: " + ($listedWorlds - $publishedWorlds | join(", ")))
      else
        ($publishedModels - $listedModels | select(. != []) | "Models no role loads: " + join(", ")),
        ($publishedWorlds - $listedWorlds | select(. != []) | "Worlds no role loads: " + join(", "))
      end'
else
  jq --arg role "$role" --slurpfile models "$models" --slurpfile worlds "$worlds" '
    def published($type): [.assets | to_entries[] | select(.value.type == $type) | .key];
    def warn($file; $kind; $missing):
      if $missing != [] then ("\($file) lists \($kind) that are not published: " + ($missing | join(", ")) + "\n" | stderr) as $_ | . else . end;
    (if $role == "all" then [$models[0][][]] elif $role == "build" then published("model") else $models[0].shared + ($models[0][$role] // []) end) as $wantedModels
    | (if $role == "all" then published("world")
       else $worlds[0][$role] // error("worlds.json has no list for role " + $role) end) as $wantedWorlds
    | warn("models.json"; "models"; $wantedModels - published("model") | unique)
    | warn("worlds.json"; "worlds"; $wantedWorlds - published("world"))
    | .assets |= with_entries(select(
        if .value.type == "model" then .key | IN($wantedModels[])
        elif .value.type == "world" then .key | IN($wantedWorlds[])
        else true end))'
fi
