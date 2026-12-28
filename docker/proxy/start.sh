#!/usr/bin/env bash
# Installs the BetterPvP proxy plugin and its config into the proxy folder, then starts Velocity.
set -euo pipefail
dir=${BPVP_PROXY_DIR:-/server}
plugin=$dir/plugins/betterpvp-proxy
mkdir -p "$plugin"
cp /opt/bpvp/betterpvp-proxy.jar "$dir/plugins/betterpvp-proxy.jar"

# LuckPerms decides who may use the build server. It reads its LUCKPERMS_* variables itself. Without its database nobody
# has a permission, so it is left out.
if [[ -n ${LUCKPERMS_DATA_ADDRESS:-} ]]; then
  cp /opt/bpvp/luckperms.jar "$dir/plugins/luckperms.jar"
else
  rm -f "$dir/plugins/luckperms.jar"
fi

# A mounted config.toml wins. Otherwise the settings come from the environment.
if [[ -f ${BPVP_PROXY_CONFIG:-/config/betterpvp-proxy.toml} ]]; then
  cp "${BPVP_PROXY_CONFIG:-/config/betterpvp-proxy.toml}" "$plugin/config.toml"
else
  database_url=
  if [[ -n ${BPVP_DB_HOST:-} ]]; then
    database_url="jdbc:postgresql://$BPVP_DB_HOST${BPVP_DB_PORT:+:$BPVP_DB_PORT}/${BPVP_DB_NAME:-betterpvp}${BPVP_DB_PARAMS:+?$BPVP_DB_PARAMS}"
  fi
  # Literal TOML strings, so MiniMessage and passwords need no escaping.
  cat > "$plugin/config.toml" <<TOML
[resourcepack]
enabled = ${BPVP_PACKS:-true}
channel = '${BPVP_PACK_CHANNEL:-staging}'
${BPVP_PACK_SERVER:+server = '$BPVP_PACK_SERVER'}
database_url = '$database_url'
database_user = '${BPVP_DB_USER:-}'
database_password = '${BPVP_DB_PASSWORD:-}'

[server_list]
motd = '${BPVP_MOTD:-<gold><bold>BetterPvP</bold></gold>}'
maintenance_motd = '${BPVP_MAINTENANCE_MOTD:-<gold><bold>BetterPvP</bold></gold><newline><red>Down for maintenance}'
maintenance_version = '${BPVP_MAINTENANCE_VERSION:-Maintenance}'

[network]
enabled = ${BPVP_NETWORK:-true}
nats_url = "${BPVP_NATS_URL:-nats://nats:4222}"
nats_token = "${BPVP_NATS_TOKEN:-}"
prefix = "${BPVP_NATS_PREFIX:-bpvp}"
proxy_name = ""
replicas = ${BPVP_NATS_REPLICAS:-1}
drain_countdown_seconds = ${BPVP_DRAIN_COUNTDOWN_SECONDS:-120}
public_address = "${BPVP_PUBLIC_ADDRESS:-${SHULKER_PROXY_PREFERRED_RECONNECT_ADDRESS:-}}"
TOML
fi

# Behind a load balancer that hides the player's address, Mojang rejects every join unless this is off.
if [[ -n ${BPVP_PREVENT_CLIENT_PROXY_CONNECTIONS:-} && -f $dir/velocity.toml ]]; then
  sed -i -E "s/^prevent-client-proxy-connections = .*/prevent-client-proxy-connections = $BPVP_PREVENT_CLIENT_PROXY_CONNECTIONS/" "$dir/velocity.toml"
fi

# Players who all join from one address, such as through a forward, count as one client to this limit.
if [[ -n ${BPVP_LOGIN_RATELIMIT:-} && -f $dir/velocity.toml ]]; then
  sed -i -E -e '/^\s*login-ratelimit = /d' -e "s/^\[advanced\]$/&\nlogin-ratelimit = $BPVP_LOGIN_RATELIMIT/" "$dir/velocity.toml"
fi

exec /__cacert_entrypoint.sh /usr/bin/run-bungeecord.sh "$@"
