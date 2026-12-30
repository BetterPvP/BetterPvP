#!/usr/bin/env bash
# Prepares the server folder for BPVP_ROLE and starts Paper. See docker/server/README.md for every variable.
set -euo pipefail
shopt -s nullglob nocaseglob

image=/opt/bpvp
dir=${BPVP_SERVER_DIR:-/data}
role=${BPVP_ROLE:-all}
mkdir -p "$dir/plugins"
cd "$dir"

jq -e --arg r "$role" 'has($r)' "$image/roles.json" >/dev/null ||
  { echo "unknown BPVP_ROLE '$role', expected one of: $(jq -r 'keys | join(", ")' "$image/roles.json")" >&2; exit 1; }

# Jars a previous start installed go first, so a new image or role never leaves an old one behind.
if [[ -f .bpvp-jars ]]; then
  while IFS= read -r jar; do rm -f "plugins/$jar"; done < .bpvp-jars
fi
: > .bpvp-jars
mapfile -t dropped < <(jq -r --arg r "$role" '.[$r][]' "$image/roles.json")
jars=()
for jar in "$image"/plugins/*.jar; do
  name=${jar##*/}
  for glob in "${dropped[@]}"; do
    # shellcheck disable=SC2053
    [[ ${name,,} == ${glob,,} ]] && continue 2
  done
  jars+=("$jar")
  echo "$name" >> .bpvp-jars
done
cp "${jars[@]}" plugins/
# The libraries plugins ask Paper for. It downloads the ones that aren't here.
if [[ -d $image/libraries ]]; then cp -r "$image/libraries" .; fi
echo "eula=true" > eula.txt

# Mounted files, such as a ConfigMap or Secret, are copied over the folder as they are.
config_dir=${BPVP_CONFIG_DIR:-/config}
if [[ -d $config_dir ]]; then
  # Kubernetes keeps a mount's real files in ..data folders, which are skipped.
  (cd "$config_dir" && find -L . -path './..*' -prune -o -type f -print) | while IFS= read -r file; do
    mkdir -p "$(dirname "$file")"
    cp -L "$config_dir/$file" "$file"
    # ${CFG_NAME} in a text file becomes the CFG_NAME variable, as Shulker's forwarding secret expects.
    case $file in
      *.yml|*.yaml|*.properties|*.toml|*.json|*.txt|*.conf)
        perl -pi -e 's/\$\{(CFG_\w+)\}/exists $ENV{$1} ? $ENV{$1} : $&/ge' "$file" ;;
    esac
  done
fi

# Paper writes white-list=true into a server.properties that leaves it out. Players are admitted by the proxy.
if ! grep -q '^white-list=' server.properties 2>/dev/null; then
  echo "white-list=false" >> server.properties
fi

# Sets <path> in a YAML file to the string or number in <value>, making the file when it is missing. write_yaml does all of
# them at once, since starting yq takes far longer than an edit.
declare -A yaml_edits=()
yaml_values=0
set_yaml() { queue_yaml "$1" "$2" "$3" ' | from_yaml'; }
set_yaml_text() { queue_yaml "$1" "$2" "$3" ''; }
queue_yaml() {
  export "YAML_$yaml_values=$3"
  yaml_edits[$1]+="${yaml_edits[$1]:+ | }$2 = (strenv(YAML_$yaml_values)$4)"
  yaml_values=$((yaml_values + 1))
}
write_yaml() {
  local file
  for file in "${!yaml_edits[@]}"; do
    mkdir -p "$(dirname "$file")"
    [[ -f $file ]] || : > "$file"
    yq -i "${yaml_edits[$file]}" "$file"
  done
  for ((; yaml_values > 0; yaml_values--)); do unset "YAML_$((yaml_values - 1))"; done
}

core=plugins/Core/config.yml
set_yaml "$core" .core.info.server "${BPVP_SERVER_NAME:-${SHULKER_SERVER_NAME:-${HOSTNAME:-$role}}}"
set_yaml "$core" .core.info.realm "${BPVP_REALM:-network}"
if [[ -n ${BPVP_DB_HOST:-} ]]; then
  password=${BPVP_DB_PASSWORD:-}
  [[ -n ${BPVP_DB_PASSWORD_FILE:-} ]] && password=$(< "$BPVP_DB_PASSWORD_FILE")
  set_yaml "$core" .core.database.global.ip "$BPVP_DB_HOST${BPVP_DB_PORT:+:$BPVP_DB_PORT}"
  set_yaml "$core" .core.database.global.databaseName "${BPVP_DB_NAME:-betterpvp}"
  set_yaml "$core" .core.database.global.username "${BPVP_DB_USER:-betterpvp}"
  set_yaml_text "$core" .core.database.global.password "$password"
  set_yaml "$core" .core.database.global.maxPoolSize "${BPVP_DB_POOL:-10}"
  set_yaml_text "$core" .core.database.global.parameters "${BPVP_DB_PARAMS:-}"
fi

# No place in the game is in the nether or the end. Paper ignores allow-nether in server.properties.
set_yaml config/paper-global.yml .misc.enable-nether false
set_yaml bukkit.yml .settings.allow-end false
# The game's own limit is 1024, and bosses have more health than that.
set_yaml spigot.yml .settings.attribute.maxHealth.max 1000000

# Any other setting, one per line: <file> <yq path> <value>, e.g. "plugins/Core/config.yml .core.network.bus nats".
while read -r file path value; do
  [[ -n $file ]] && set_yaml "$file" "$path" "$value"
done <<<"${BPVP_CONFIG_SET:-}"

# Without this, Golem sends every change of a model through PacketEvents, which has no use for them and makes that
# several times slower.
set_yaml plugins/Golem/config.yml .forma.skip-handlers '[pe-encoder-packetevents]'
# Its mobs, on the roles that run dungeons, events and camps, where settlers are some.
case $role in
  all|dungeon|event|camp) set_yaml plugins/Golem/config.yml .modules.anima true ;;
esac
if [[ -n ${GOLEM_WEBSITE_KEY:-} ]]; then
  set_yaml plugins/Golem/config.yml .website.address "${GOLEM_WEBSITE_ADDRESS:?is needed with GOLEM_WEBSITE_KEY}"
  set_yaml plugins/Golem/config.yml .website.key "$GOLEM_WEBSITE_KEY"
  # The rules on that website say which mobs each group of servers gets.
  set_yaml plugins/Golem/config.yml .website.group "$role"
fi
# What that website gave a server last, for one that starts while the website is down. Without a key Golem never uses the
# folder.
if [[ -n ${ASSETS_CACHE:-} ]]; then
  set_yaml plugins/Golem/config.yml .website.copies "$ASSETS_CACHE/golem-website"
fi
write_yaml

# Build assets: structures into plugins/Core/schematics, the worlds worlds.json lists for the role into worlds/<name>, and
# the models models.json lists for it into plugins/Golem/models, with those that are placed in its worlds and
# structures. The image pins a release for every role but build. ASSETS_RELEASE=latest pulls the newest instead.
# ASSETS_CACHE is a folder the machine's servers share, so each version is downloaded once.
if [[ -n ${ASSETS_BUCKET:-} ]]; then
  : "${ASSETS_AWS_ACCESS_KEY_ID:?}" "${ASSETS_AWS_SECRET_ACCESS_KEY:?}" "${ASSETS_RESTIC_PASSWORD:?}"
  region=${ASSETS_REGION:-us-east-2}
  # The machine's servers share the tool and restic's cache, which holds the record of every published version
  shared=/tmp
  if [[ -n ${ASSETS_CACHE:-} && -w $ASSETS_CACHE ]]; then shared=$ASSETS_CACHE; fi
  tool=$image/assets
  if [[ ! -x $tool ]]; then
    export ASSETS_REGION=$region
    # A folder that is writable can still be full
    tool=$("$image/assets-tool.sh" "$shared") || { shared=/tmp; tool=$("$image/assets-tool.sh" "$shared"); }
  fi
  with_assets_login() {
    AWS_ACCESS_KEY_ID=$ASSETS_AWS_ACCESS_KEY_ID AWS_SECRET_ACCESS_KEY=$ASSETS_AWS_SECRET_ACCESS_KEY BUCKET=$ASSETS_BUCKET \
      REGION=$region RESTIC_PASSWORD=$ASSETS_RESTIC_PASSWORD ASSETS_READ_ONLY=1 RESTIC_CACHE_DIR=$shared/.restic "$@"
  }
  pinned=${ASSETS_RELEASE:-$image/assets-release.json}
  release=$(mktemp)
  # Builders can pick a model as soon as it is published
  if [[ $role != build && $pinned != latest && -f $pinned ]]; then cp "$pinned" "$release"; else with_assets_login "$tool" release > "$release"; fi
  role_release=$(mktemp)
  "$image/role-assets.sh" "$role" "$image/models.json" "$image/worlds.json" < "$release" > "$role_release"
  # The templates of a previous start go back first, so the pull finds what it already has.
  if [[ -d templates ]]; then
    mkdir -p worlds
    rm -rf worlds/templates
    mv templates worlds/templates
  fi
  with_assets_login "$image/pull-assets.sh" "$tool" "$role_release" . "${ASSETS_CACHE:-}"
  # Known once the worlds and structures are there
  used_release=$(mktemp)
  "$image/used-models.sh" "$release" "$role_release" . > "$used_release"
  if jq -e '.assets != {}' "$used_release" >/dev/null; then
    with_assets_login "$image/pull-assets.sh" "$tool" "$used_release" . "${ASSETS_CACHE:-}"
  fi
fi

# The server lists and can load anything under worlds, so the templates it only copies are kept beside it.
if [[ -d worlds/templates && ! -e templates ]]; then
  mv worlds/templates templates
fi

"$image/default-world.sh" "$role" "$image/default-worlds.json"

echo "Starting $role on build ${BPVP_REVISION:-dev} with $(wc -l < .bpvp-jars) plugin jars"
# Under Agones, health follows the Paper process, so a slow start or a long tick never gets the server deleted.
if [[ -n ${AGONES_SDK_HTTP_PORT:-} ]]; then
  (
    while kill -0 $$ 2>/dev/null; do
      curl -fsS -m 2 -o /dev/null -X POST -H 'Content-Type: application/json' -d '{}' "http://localhost:$AGONES_SDK_HTTP_PORT/health" 2>/dev/null || true
      sleep 5
    done
  ) &
fi

# What Java learned in practice.sh. Java ignores a cache that doesn't fit its options and starts without it.
# Java maps it at the address it was made for, so servers on one machine share it. Moved, each holds a copy of most of it.
cache=()
if [[ -f $image/startup.aot && ${JAVA_OPTS:-} != *-XX:AOT* ]]; then cache=("-XX:AOTCache=$image/startup.aot" -XX:+UnlockDiagnosticVMOptions -XX:ArchiveRelocationMode=0); fi

# Without disableMigrationDelay, Paper waits 30 seconds before it converts a map. PrepareJars.java already moved the
# image's plugins to the current API. The console reads plain lines, since setting up its line editor takes time.
# spark records only when asked, since its recording all day takes a fifth of an idle server's processor time.
# shellcheck disable=SC2086
exec java ${JAVA_OPTS:--XX:MaxRAMPercentage=75 -XX:+UseG1GC -XX:+UseCompactObjectHeaders} "${cache[@]}" \
  -Dterminal.jline=false -Dspark.backgroundProfiler=false -Dpaper.disableMigrationDelay=true -Dpaper.disableOldApiSupport=true -cp "$(< "$image/paper/classpath")" org.bukkit.craftbukkit.Main \
  --nogui --world-container worlds ${SERVER_ARGS:-}
