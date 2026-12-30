# The one server image every role runs. Build it from the context stage.sh makes:
#   docker/server/stage.sh build/image && docker build -t ghcr.io/betterpvp/server:dev build/image
# The tools, with no jars in them. The Server image workflow caches this stage and nothing after it.
FROM eclipse-temurin:25-jre-noble AS tools

ARG RESTIC_VERSION=0.19.1
ARG RESTIC_SHA256=f415415624dcc452f2a02b8c33641791a8c6d6d3b65bbb3543fcf9a25151585c
ARG YQ_VERSION=v4.54.3
ARG YQ_SHA256=129534601871538efe0ba4c5e62a34fb1d5f469bcb975c4fddeb467d82974973
# Packages come from this mirror rather than archive.ubuntu.com and security.ubuntu.com, which once went unreachable
# for every build at once. The Azure mirror is the one GitHub's runners sit next to.
ARG UBUNTU_MIRROR=http://azure.archive.ubuntu.com/ubuntu

# GitHub release downloads fail now and then on CI runners, so curl retries them. Each attempt is capped, since a
# stalled download once held a build until the job timed out. apt retries its downloads the same way.
RUN sed -i -e "s|http://archive.ubuntu.com/ubuntu|${UBUNTU_MIRROR}|g" -e "s|http://security.ubuntu.com/ubuntu|${UBUNTU_MIRROR}|g" \
      /etc/apt/sources.list.d/ubuntu.sources \
 && apt-get -o Acquire::Retries=5 -o Acquire::http::Timeout=30 update \
 && apt-get -o Acquire::Retries=5 -o Acquire::http::Timeout=30 install -y --no-install-recommends bsdextrautils bzip2 ca-certificates curl jq unzip \
 && rm -rf /var/lib/apt/lists/* \
 && curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 --connect-timeout 20 --max-time 300 -o /tmp/restic.bz2 "https://github.com/restic/restic/releases/download/v${RESTIC_VERSION}/restic_${RESTIC_VERSION}_linux_amd64.bz2" \
 && echo "${RESTIC_SHA256}  /tmp/restic.bz2" | sha256sum -c - \
 && bunzip2 -c /tmp/restic.bz2 > /usr/local/bin/restic && chmod 755 /usr/local/bin/restic && rm /tmp/restic.bz2 \
 && curl -fsSL --retry 5 --retry-all-errors --retry-delay 3 --connect-timeout 20 --max-time 300 -o /usr/local/bin/yq "https://github.com/mikefarah/yq/releases/download/${YQ_VERSION}/yq_linux_amd64" \
 && echo "${YQ_SHA256}  /usr/local/bin/yq" | sha256sum -c - \
 && chmod 755 /usr/local/bin/yq

# Paper as it is once started: its jar holds patches for Minecraft's own server, which is downloaded here instead of at
# every start. `classpath` lists its files, since a startup cache only works when Java starts Paper itself.
FROM tools AS paper
WORKDIR /opt/bpvp/paper
COPY paper.jar /tmp/paper.jar
RUN java -Dpaperclip.patchonly=true -jar /tmp/paper.jar \
 && rm -r cache \
 && { unzip -p /tmp/paper.jar META-INF/versions.list | sed 's|.*\t|/opt/bpvp/paper/versions/|'; \
      unzip -p /tmp/paper.jar META-INF/libraries.list | sed 's|.*\t|/opt/bpvp/paper/libraries/|'; } | paste -sd: > classpath \
 && tr ':' '\n' < classpath | xargs ls > /dev/null

# The jars. Some are paid and Minecraft's may not be shared, so these layers must stay out of the Actions cache, which
# pull requests can read.
FROM tools
COPY --from=paper /opt/bpvp/paper /opt/bpvp/paper
COPY bpvp/ /opt/bpvp/
COPY entrypoint.sh /usr/local/bin/bpvp-server
RUN chmod 755 /usr/local/bin/bpvp-server && mkdir -p /data && chown 1000:1000 /data

ARG REVISION=dev
ENV BPVP_ROLE=all \
    BPVP_REVISION=${REVISION}
LABEL org.opencontainers.image.source="https://github.com/BetterPvP/BetterPvP" \
      org.opencontainers.image.revision="${REVISION}"

USER 1000
WORKDIR /data
EXPOSE 25565
ENTRYPOINT ["/usr/local/bin/bpvp-server"]
