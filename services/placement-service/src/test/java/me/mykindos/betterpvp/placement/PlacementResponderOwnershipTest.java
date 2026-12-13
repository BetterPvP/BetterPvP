package me.mykindos.betterpvp.placement;

import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import io.nats.client.MessageHandler;
import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import me.mykindos.betterpvp.network.protocol.Subjects;
import me.mykindos.betterpvp.service.lease.OwnerLease;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Only the instance holding the owner lease answers placement requests, since its promises live in its memory. These
 * tests hand the responder a lease in memory and a NATS connection that records what it subscribes to and sends.
 */
class PlacementResponderOwnershipTest {

    private static final Duration TTL = Duration.ofMillis(400);
    private static final String PREFIX = "owner";

    private final Connection connection = mock(Connection.class);
    private final Dispatcher dispatcher = mock(Dispatcher.class);
    private final MemoryLease lease = new MemoryLease("first");
    private final AtomicInteger deposed = new AtomicInteger();
    private MessageHandler handler;
    private PlacementResponder responder;

    @BeforeEach
    void setUp() {
        final ArgumentCaptor<MessageHandler> handlers = ArgumentCaptor.forClass(MessageHandler.class);
        when(connection.createDispatcher(handlers.capture())).thenReturn(dispatcher);
        responder = new PlacementResponder(connection, mock(Placer.class), mock(JoinRouter.class), "placement-test",
                lease, deposed::incrementAndGet);
        responder.start(PREFIX);
        handler = handlers.getValue();
    }

    @AfterEach
    void tearDown() {
        responder.close();
    }

    @Test
    void theLeaseHolderSubscribesToPlacementRequests() {
        assertTrue(responder.isAnswering());
        verify(dispatcher).subscribe(Subjects.bus(PREFIX, PlacementMessages.PLACE), "placement");
    }

    @Test
    void anInstanceWhoseLeaseIsTakenStopsAnsweringAndSaysSo() throws Exception {
        lease.holder = "second";

        eventually(() -> deposed.get() == 1);

        assertFalse(responder.isAnswering());
        verify(dispatcher).unsubscribe(Subjects.bus(PREFIX, PlacementMessages.PLACE));
        assertEquals(1, deposed.get());
    }

    @Test
    void aDeposedInstanceSendsNoAnswerToARequestStillOnItsWay() throws Exception {
        lease.holder = "second";
        eventually(() -> deposed.get() == 1);

        handler.onMessage(request("_INBOX.late"));

        verify(connection, never()).publish(anyString(), any(byte[].class));
    }

    @Test
    void aMessageNobodyWaitsForIsIgnored() throws Exception {
        handler.onMessage(request(null));

        verify(connection, never()).publish(anyString(), any(byte[].class));
    }

    private static Message request(@Nullable String replyTo) {
        final Message message = mock(Message.class);
        when(message.getReplyTo()).thenReturn(replyTo);
        when(message.getSubject()).thenReturn(Subjects.bus(PREFIX, PlacementMessages.PLACE));
        when(message.getData()).thenReturn(new byte[0]);
        return message;
    }

    private static void eventually(BooleanSupplier condition) throws InterruptedException {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "never happened");
            Thread.sleep(25);
        }
    }

    // An owner lease kept in memory, so the test decides who holds it
    private static final class MemoryLease extends OwnerLease {

        private final String instance;
        private volatile @Nullable String holder;

        MemoryLease(String instance) {
            super(null, instance, TTL);
            this.instance = instance;
        }

        @Override
        public boolean acquire() {
            if (holder != null && !holder.equals(instance)) {
                return false;
            }
            holder = instance;
            return true;
        }

        @Override
        public boolean renew() {
            return holder == null ? acquire() : holder.equals(instance);
        }

        @Override
        public void release() {
            if (instance.equals(holder)) {
                holder = null;
            }
        }
    }
}
