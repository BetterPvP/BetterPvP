# The Velocity proxy with the BetterPvP proxy plugin, for Shulker's ProxyFleet:
#   ./gradlew :proxy:shadowJar && cp build/proxy.jar docker/proxy/ && docker build -t ghcr.io/betterpvp/proxy:local docker/proxy
FROM itzg/mc-proxy:2026.11.2-java25
ARG REVISION=dev
# ADD gives a folder it creates the mode of its file, and the proxy's user can't open a folder with mode 644
RUN mkdir -p /opt/bpvp
ADD --chmod=644 --checksum=sha256:892f411aa82f0690054279679c919f566a8a78e9ce12117454595240b8a9ff3c \
  https://cdn.modrinth.com/data/Vebnzrzj/versions/tjCAiB2t/LuckPerms-Velocity-5.5.95.jar /opt/bpvp/luckperms.jar
COPY proxy.jar /opt/bpvp/betterpvp-proxy.jar
COPY start.sh /usr/local/bin/bpvp-proxy
# Shulker binds Velocity to 25577. Naming it spares the health check a JVM start, which outlasts the probe timeout.
ENV BPVP_REVISION=${REVISION} SERVER_PORT=25577
LABEL org.opencontainers.image.source="https://github.com/BetterPvP/BetterPvP" \
      org.opencontainers.image.revision="${REVISION}"
ENTRYPOINT ["/usr/local/bin/bpvp-proxy"]
