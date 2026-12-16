#!/usr/bin/env bash
# Filters an assets release manifest (stdin) down to what one role needs: every structure and world, and the models
# models.json lists under "shared" or the role. Role all gets the models of every role.
#   role-models.sh <role> <models.json> < release.json
# Models listed for the role that the release does not have are named on stderr.
#   role-models.sh --check <models.json> < release.json
#
# --check fails when models.json lists a model the release does not have, and prints the models no role loads.
set -euo pipefail
role=${1:?usage: role-models.sh <role|--check> <models.json>}
models=${2:?usage: role-models.sh <role|--check> <models.json>}

if [[ $role == --check ]]; then
  jq -r --slurpfile lists "$models" '
    ([$lists[0][][]] | unique) as $listed
    | ([.assets | to_entries[] | select(.value.type == "model") | .key]) as $published
    | if ($listed - $published) != [] then
        error("models.json lists models that are not published: " + ($listed - $published | join(", ")))
      elif ($published - $listed) != [] then
        "Models no role loads: " + ($published - $listed | join(", "))
      else empty end'
else
  jq --arg role "$role" --slurpfile lists "$models" '
    (if $role == "all" then [$lists[0][][]] else $lists[0].shared + ($lists[0][$role] // []) end) as $wanted
    | ($wanted - [.assets | to_entries[] | select(.value.type == "model") | .key] | unique) as $missing
    | if $missing != [] then ("models.json lists models that are not published: " + ($missing | join(", ")) + "\n" | stderr) as $_ | . else . end
    | .assets |= with_entries(select(.value.type != "model" or (.key | IN($wanted[]))))'
fi
