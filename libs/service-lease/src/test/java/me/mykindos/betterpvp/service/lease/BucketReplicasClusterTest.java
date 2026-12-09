package me.mykindos.betterpvp.service.lease;

import io.nats.client.Connection;
import io.nats.client.JetStreamManagement;
import io.nats.client.Nats;
import io.nats.client.api.StreamConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** On a real three-node NATS cluster, a bucket made with one replica is raised to three when opened again. */
class BucketReplicasClusterTest {

    private static final Duration TTL = Duration.ofSeconds(6);
    private static final List<GenericContainer<?>> NODES = new ArrayList<>();
    private static Network network;
    private static Connection connection;

    @BeforeAll
    static void startCluster() throws Exception {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not running");
        network = Network.newNetwork();
        for (String node : List.of("n1", "n2", "n3")) {
            final GenericContainer<?> container = new GenericContainer<>(DockerImageName.parse("nats:2.11-alpine"))
                    .withNetwork(network)
                    .withNetworkAliases(node)
                    .withCommand("-js", "--server_name", node, "--cluster_name", "bpvp",
                            "--cluster", "nats://0.0.0.0:6222",
                            "--routes", "nats://n1:6222,nats://n2:6222,nats://n3:6222")
                    .withExposedPorts(4222)
                    .waitingFor(Wait.forLogMessage(".*Server is ready.*", 1));
            NODES.add(container);
        }
        NODES.parallelStream().forEach(GenericContainer::start);
        final GenericContainer<?> first = NODES.getFirst();
        connection = Nats.connect("nats://" + first.getHost() + ":" + first.getMappedPort(4222));
        awaitJetStream(connection.jetStreamManagement());
    }

    @AfterAll
    static void stopCluster() throws Exception {
        if (connection != null) {
            connection.close();
        }
        NODES.forEach(GenericContainer::stop);
        if (network != null) {
            network.close();
        }
    }

    @Test
    void anOwnerBucketMadeWithOneReplicaIsRaisedToThreeAndKeepsItsDuplicateWindow() throws Exception {
        OwnerLease.open(connection, "raise", "sessions", "pod-a", TTL, 1);
        final JetStreamManagement streams = connection.jetStreamManagement();
        assertEquals(1, streams.getStreamInfo("KV_raise-sessions-owner").getConfiguration().getReplicas());

        final OwnerLease lease = OwnerLease.open(connection, "raise", "sessions", "pod-a", TTL, 3);

        final StreamConfiguration raised = streams.getStreamInfo("KV_raise-sessions-owner").getConfiguration();
        assertEquals(3, raised.getReplicas());
        assertEquals(TTL, raised.getDuplicateWindow());
        assertEquals(TTL, raised.getMaxAge());
        assertTrue(acquireOnceSettled(lease), "the raised bucket still holds a lease");
    }

    /**
     * Writes time out for a moment after a raise while the stream re-forms on its new replicas. The owner's timer
     * retries the same way.
     */
    private static boolean acquireOnceSettled(OwnerLease lease) throws Exception {
        final long deadline = System.currentTimeMillis() + 30_000;
        while (true) {
            try {
                return lease.acquire();
            } catch (IOException settling) {
                if (System.currentTimeMillis() > deadline) {
                    throw settling;
                }
                Thread.sleep(250);
            }
        }
    }

    /** A cluster answers JetStream calls only once it has elected a leader. */
    private static void awaitJetStream(JetStreamManagement streams) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 30_000;
        while (true) {
            try {
                streams.getAccountStatistics();
                return;
            } catch (Exception notYet) {
                if (System.currentTimeMillis() > deadline) {
                    throw new IllegalStateException("The NATS cluster never offered JetStream", notYet);
                }
                Thread.sleep(250);
            }
        }
    }
}
