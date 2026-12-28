# One image per standalone service, built from its Gradle installDist output:
#   ./gradlew :clans-service:installDist
#   docker build -f docker/service/Dockerfile --build-arg SERVICE=clans-service services/clans-service/build/install/clans-service
FROM eclipse-temurin:25-jre-noble
ARG SERVICE
ARG REVISION=dev
COPY . /opt/service/
RUN ln -s "/opt/service/bin/${SERVICE}" /usr/local/bin/service
# Java needs about 105 MB beside the heap, and both have to fit in the container. Out of heap it exits, so Kubernetes
# restarts it instead of leaving it running and broken. A chart adds options in <SERVICE>_OPTS, which leaves these alone.
ENV BPVP_REVISION=${REVISION} \
    JAVA_OPTS="-XX:MaxRAMPercentage=50 -XX:+ExitOnOutOfMemoryError"
LABEL org.opencontainers.image.source="https://github.com/BetterPvP/BetterPvP" \
      org.opencontainers.image.revision="${REVISION}"
USER 1000
WORKDIR /opt/service
ENTRYPOINT ["/usr/local/bin/service"]
