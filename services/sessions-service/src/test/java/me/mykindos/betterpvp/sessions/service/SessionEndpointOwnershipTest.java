package me.mykindos.betterpvp.sessions.service;

import me.mykindos.betterpvp.service.lease.OwnerLease;
import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Who answers, decided tick by tick on a clock the test moves, with the lease held in memory. */
class SessionEndpointOwnershipTest {

    private static final Duration TTL = Duration.ofSeconds(6);

    private final AtomicLong nanos = new AtomicLong(1_000_000_000L);
    private final AtomicInteger deposed = new AtomicInteger();
    private final MemoryLease lease = new MemoryLease("owner");
    private SessionEndpoint endpoint;

    @BeforeEach
    void setUp() {
        final Connection connection = mock(Connection.class);
        when(connection.createDispatcher(any())).thenReturn(mock(Dispatcher.class));
        endpoint = new SessionEndpoint(connection, "test", new LeaseBook(10_000, 10_000, System::currentTimeMillis),
                mock(ScheduledExecutorService.class), 10_000, lease, deposed::incrementAndGet, nanos::get);
    }

    @Test
    void anOwnerWhoseLeaseIsTakenStopsAnsweringForGood() {
        endpoint.start();
        assertTrue(endpoint.answering());

        // Another instance takes the key, as if this one had stalled past its TTL
        lease.holder = "usurper";
        endpoint.keepOwnership();

        assertFalse(endpoint.isServing());
        assertEquals(1, deposed.get());

        lease.holder = null;
        endpoint.keepOwnership();
        assertFalse(endpoint.isServing(), "a deposed instance took the lease again with an old book");
        assertEquals(1, deposed.get());
    }

    @Test
    void anOwnerCutOffFromNatsStopsAnsweringBeforeTheKeyCanExpireAndCarriesOnOnceItRenews() {
        endpoint.start();
        lease.unreachable = true;

        nanos.addAndGet(TTL.toNanos() / 2);
        endpoint.keepOwnership();
        assertTrue(endpoint.answering());

        nanos.addAndGet(TTL.toNanos() / 4);
        endpoint.keepOwnership();
        assertFalse(endpoint.answering(), "answered on a lease another instance may hold by now");
        assertTrue(endpoint.isServing());

        lease.unreachable = false;
        endpoint.keepOwnership();
        assertTrue(endpoint.answering());
        assertEquals(0, deposed.get());
    }

    @Test
    void aStandbyAnswersOnlyOnceItHoldsTheLease() {
        lease.holder = "first";
        endpoint.start();
        assertFalse(endpoint.isServing());

        endpoint.keepOwnership();
        assertFalse(endpoint.isServing());

        lease.holder = null;
        endpoint.keepOwnership();
        assertTrue(endpoint.answering());
    }

    /** The owner key as a field, so the test decides who holds it and whether NATS answers. */
    private static final class MemoryLease extends OwnerLease {

        private final String instance;
        private @Nullable String holder;
        private boolean unreachable;

        MemoryLease(String instance) {
            super(null, instance, TTL);
            this.instance = instance;
        }

        @Override
        public boolean acquire() throws IOException {
            reach();
            if (holder != null && !holder.equals(instance)) {
                return false;
            }
            holder = instance;
            return true;
        }

        @Override
        public boolean renew() throws IOException {
            reach();
            if (holder == null) {
                return acquire();
            }
            return holder.equals(instance);
        }

        @Override
        public void release() {
            if (instance.equals(holder)) {
                holder = null;
            }
        }

        private void reach() throws IOException {
            if (unreachable) {
                throw new IOException("NATS is down");
            }
        }
    }
}
