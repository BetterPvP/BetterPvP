package me.mykindos.betterpvp.proxy.network;

import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Takes this proxy out of the load balancer, so new connections, transferred players included, go elsewhere. */
@FunctionalInterface
public interface ServiceExit {

    void leave();

    /**
     * Shulker's readiness probe fails while this file exists, and Kubernetes then drops the proxy from the
     * {@code proxy} Service. The probe runs every 10 seconds and needs three failures, so allow about 35 seconds.
     */
    Path SHULKER_DRAIN_LOCK = Path.of("/tmp/drain-lock");

    /** Leaves by creating {@code lock}. Outside a pod the file does nothing, which is harmless. */
    static ServiceExit lockFile(Path lock, Logger logger) {
        return () -> {
            try {
                if (Files.notExists(lock)) {
                    Files.createFile(lock);
                }
                logger.info("Created {}, so the load balancer stops sending players here", lock);
            } catch (IOException e) {
                logger.warn("Could not create {}, so moved players may land on this proxy again", lock, e);
            }
        };
    }
}
