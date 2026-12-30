# The one server image every role runs. Build it from the context stage.sh makes:
#   docker/server/stage.sh build/image && docker build -t ghcr.io/betterpvp/server:dev build/image

# Raise it together with the jmods and their checksum below
ARG JAVA=25.0.5.1_2
FROM eclipse-temurin:${JAVA}-jre-noble AS runtime

# Java, with one change that lets its startup cache hold a whole server, see README.md
FROM eclipse-temurin:${JAVA}-jdk-noble AS java
ADD --checksum=sha256:dc3ddb2debedd571473622a77e847dc6627959e7031f0a8ff17ad88b8f4f7f20 \
  https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jmods_x64_linux_hotspot_25.0.5.1_2.tar.gz /tmp/jmods.tar.gz
COPY java/ /build/
COPY --from=runtime /opt/java/openjdk/release /build/release
RUN mkdir /tmp/jmods && tar -xzf /tmp/jmods.tar.gz -C /tmp/jmods --strip-components 1 \
 && bash /build/build.sh /tmp/jmods /build/release /build/modules

# The tools, with no jars in them. The Server image workflow caches this stage and nothing after it.
FROM runtime AS tools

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
COPY --from=java /build/modules /opt/java/openjdk/lib/modules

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

# The jars, with the work done on them that a server would otherwise do at every start.
FROM java AS jars
COPY --from=paper /opt/bpvp/paper /opt/bpvp/paper
COPY bpvp/ /out/
COPY PrepareJars.java /build/
RUN java -cp "$(cat /opt/bpvp/paper/classpath)" /build/PrepareJars.java /opt/bpvp/paper/libraries /out/plugins

# Some jars are paid and Minecraft's may not be shared, so these layers must stay out of the Actions cache, which pull
# requests can read.
FROM tools
COPY --from=jars /opt/bpvp/paper /opt/bpvp/paper
COPY --from=jars /out/ /opt/bpvp/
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
