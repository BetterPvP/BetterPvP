#!/usr/bin/env bash
# Filters an assets release manifest down to the models that a server's worlds and structures use and its role doesn't
# load yet. The build server publishes both with a file that lists the groups of the models that are placed in them.
#   used-models.sh <release.json> <the role's release.json> <server folder>
# Groups that the release does not have are named on stderr. The server skips those models.
set -euo pipefail
usage="usage: used-models.sh <release.json> <the role's release.json> <server folder>"
release=${1:?$usage}
loaded=${2:?$usage}
server=${3:?$usage}

mkdir -p "$server/worlds" "$server/plugins/Core/schematics"
used=$(find "$server/worlds" "$server/plugins/Core/schematics" -name '*placed-models.json' -exec cat {} + | jq -s 'add // [] | unique')
jq --argjson used "$used" --slurpfile loaded "$loaded" '
  ($used - [.assets | to_entries[] | select(.value.type == "model") | .key]) as $missing
  | if $missing != [] then ("Worlds or structures use models that are not published: " + ($missing | join(", ")) + "\n" | stderr) as $_ | . else . end
  | .assets |= with_entries(select(.value.type == "model" and (.key | IN($used[])) and (.key | in($loaded[0].assets) | not)))' "$release"
