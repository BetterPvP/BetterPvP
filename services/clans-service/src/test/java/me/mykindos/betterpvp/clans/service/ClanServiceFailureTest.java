package me.mykindos.betterpvp.clans.service;

import io.nats.client.Connection;
import io.nats.client.Dispatcher;
import io.nats.client.Message;
import io.nats.client.MessageHandler;
import me.mykindos.betterpvp.clans.protocol.ClanChange;
import me.mykindos.betterpvp.clans.protocol.ClanMembership;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.network.protocol.EnvelopeCodec;
import me.mykindos.betterpvp.network.protocol.NetworkEnvelope;
import me.mykindos.betterpvp.network.protocol.Subjects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** What the service answers when a request cannot be read or the store fails, with NATS and the store mocked. */
class ClanServiceFailureTest {

    private static final String PREFIX = "test";
    private static final String REPLY_TO = "_INBOX.answer";

    private final EnvelopeCodec codec = new EnvelopeCodec();
    private final Connection nats = mock(Connection.class);
    private final ClanStore store = mock(ClanStore.class);
    private MessageHandler mutations;
    private MessageHandler memberships;

    @BeforeEach
    void start() {
        final ArgumentCaptor<MessageHandler> handlers = ArgumentCaptor.forClass(MessageHandler.class);
        when(nats.createDispatcher(handlers.capture())).thenReturn(mock(Dispatcher.class));
        final ClanService service = new ClanService(nats, store, PREFIX);
        service.start();
        mutations = handlers.getAllValues().get(0);
        memberships = handlers.getAllValues().get(1);
    }

    @Test
    void aStoreThatFailsRefusesTheMutationAndAnnouncesNothing() throws Exception {
        when(store.apply(any())).thenThrow(new SQLException("connection refused"));

        mutations.onMessage(request(ClanTopics.MUTATE, rename().toPayload(), false, REPLY_TO));

        final ClanReply reply = ClanReply.fromPayload(published(REPLY_TO).getPayload());
        assertFalse(reply.isApplied());
        assertEquals("The clan store failed", reply.getError());
        verify(nats, never()).publish(eq(Subjects.bus(PREFIX, ClanTopics.CHANGED)), any(byte[].class));
    }

    @Test
    void aRefusalIsSentBackWithItsReason() throws Exception {
        when(store.apply(any())).thenThrow(new ClanRefusal("No clan 1"));

        mutations.onMessage(request(ClanTopics.MUTATE, rename().toPayload(), false, REPLY_TO));

        assertEquals("No clan 1", ClanReply.fromPayload(published(REPLY_TO).getPayload()).getError());
    }

    @Test
    void aMutationWithoutAnOpIsRefusedAsMalformed() throws Exception {
        mutations.onMessage(request(ClanTopics.MUTATE, Map.of("clan", "1"), false, REPLY_TO));

        final ClanReply reply = ClanReply.fromPayload(published(REPLY_TO).getPayload());
        assertFalse(reply.isApplied());
        assertTrue(reply.getError().startsWith("Malformed mutation"), reply.getError());
        verify(store, never()).apply(any());
    }

    @Test
    void aMutationToldWithoutWaitingIsStillAppliedAndAnnounced() throws Exception {
        when(store.apply(any())).thenReturn(new ClanStore.Applied(7, null, false));

        mutations.onMessage(request(ClanTopics.MUTATE, rename().toPayload(), false, null));

        final ClanChange change = ClanChange.fromPayload(published(Subjects.bus(PREFIX, ClanTopics.CHANGED)).getPayload());
        assertEquals(new ClanChange(7, ClanOp.RENAME, List.of(1L)), change);
        verify(nats, never()).publish(eq(REPLY_TO), any(byte[].class));
    }

    @Test
    void anUnreadableMutationOrAnotherServicesReplyIsDropped() throws Exception {
        mutations.onMessage(message("not an envelope".getBytes(StandardCharsets.UTF_8), REPLY_TO));
        mutations.onMessage(request(ClanTopics.MUTATE, rename().toPayload(), true, REPLY_TO));

        verify(store, never()).apply(any());
        verify(nats, never()).publish(anyString(), any(byte[].class));
    }

    @Test
    void aMembershipQuestionIsAnsweredOnlyWhenSomeoneWaitsForIt() throws Exception {
        final UUID player = UUID.randomUUID();
        when(store.clanOf(player, "network")).thenReturn(OptionalLong.of(4));
        final Map<String, String> asked = Map.of(ClanMembership.PLAYER, player.toString(), ClanMembership.REALM, "network");

        memberships.onMessage(request(ClanTopics.MEMBERSHIP, asked, false, null));
        memberships.onMessage(request(ClanTopics.MEMBERSHIP, asked, true, REPLY_TO));
        verify(nats, never()).publish(anyString(), any(byte[].class));

        memberships.onMessage(request(ClanTopics.MEMBERSHIP, asked, false, REPLY_TO));
        assertEquals("4", published(REPLY_TO).getPayload().get(ClanMembership.CLAN));
    }

    @Test
    void aMembershipQuestionTheStoreCannotAnswerGetsNoAnswer() throws Exception {
        when(store.clanOf(any(), any())).thenThrow(new SQLException("connection refused"));

        memberships.onMessage(request(ClanTopics.MEMBERSHIP,
                Map.of(ClanMembership.PLAYER, UUID.randomUUID().toString(), ClanMembership.REALM, "network"), false,
                REPLY_TO));
        memberships.onMessage(request(ClanTopics.MEMBERSHIP,
                Map.of(ClanMembership.PLAYER, "not-a-uuid", ClanMembership.REALM, "network"), false, REPLY_TO));

        verify(nats, never()).publish(anyString(), any(byte[].class));
    }

    private static ClanMutation rename() {
        return ClanMutation.builder().op(ClanOp.RENAME).clan(1L).name("Bravo").build();
    }

    private Message request(String topic, Map<String, String> payload, boolean isReply, String replyTo) {
        return message(codec.encode(new NetworkEnvelope(topic, "camp-1", UUID.randomUUID().toString(), isReply, payload)),
                replyTo);
    }

    private static Message message(byte[] data, String replyTo) {
        final Message message = mock(Message.class);
        when(message.getData()).thenReturn(data);
        when(message.getReplyTo()).thenReturn(replyTo);
        return message;
    }

    private NetworkEnvelope published(String subject) throws Exception {
        final ArgumentCaptor<byte[]> body = ArgumentCaptor.forClass(byte[].class);
        verify(nats).publish(eq(subject), body.capture());
        return codec.decode(body.getValue());
    }

}
