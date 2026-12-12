package me.mykindos.betterpvp.core.chat.filter;

import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.channels.IChatChannel;
import me.mykindos.betterpvp.core.chat.channels.ServerChatChannel;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A message caught by the shadow filter still looks sent to its author, but only the author and admins see it, and
 * admins are told. Admins' own messages and other channels are left alone.
 */
class ChatFilterListenerTest {

    private final ShadowChatFilterManager filter = mock(ShadowChatFilterManager.class);
    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private PlayerMock author;
    private PlayerMock admin;
    private ChatFilterListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        author = server.addPlayer();
        admin = server.addPlayer();
        server.addPlayer();
        final Client authorClient = client(author, false);
        final Client adminClient = client(admin, true);
        when(clientManager.search().online(author)).thenReturn(authorClient);
        when(clientManager.search().online(admin)).thenReturn(adminClient);
        when(clientManager.getOnline()).thenReturn(Set.of(authorClient, adminClient));
        when(filter.containsFilteredWord(anyString())).thenAnswer(call -> call.<String>getArgument(0).contains("bad"));
        listener = new ChatFilterListener(filter, clientManager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aFilteredMessageReachesOnlyItsAuthorAndAdmins() {
        final ChatSentEvent event = sent(author, ServerChatChannel.getInstance(), "something bad");

        listener.onChatSent(event);

        assertNotSame(ServerChatChannel.getInstance(), event.getChannel());
        assertEquals(Set.of(author, admin), Set.copyOf(event.getChannel().getAudience(author)));
        verify(clientManager).sendMessageToRank(eq("Filter"), any(Component.class), eq(Rank.ADMIN));
    }

    @Test
    void aCleanMessageGoesToEveryone() {
        final ChatSentEvent event = sent(author, ServerChatChannel.getInstance(), "something fine");

        listener.onChatSent(event);

        assertSame(ServerChatChannel.getInstance(), event.getChannel());
    }

    @Test
    void anAdminsMessageIsNeverFiltered() {
        final ChatSentEvent event = sent(admin, ServerChatChannel.getInstance(), "something bad");

        listener.onChatSent(event);

        assertSame(ServerChatChannel.getInstance(), event.getChannel());
        verify(clientManager, never()).sendMessageToRank(anyString(), any(Component.class), any());
    }

    @Test
    void onlyTheServerChannelIsFiltered() {
        final IChatChannel clanChannel = mock(IChatChannel.class);
        when(clanChannel.getChannel()).thenReturn(ChatChannel.CLAN);
        final ChatSentEvent event = sent(author, clanChannel, "something bad");

        listener.onChatSent(event);

        assertSame(clanChannel, event.getChannel());
    }

    private static ChatSentEvent sent(PlayerMock player, IChatChannel channel, String text) {
        return new ChatSentEvent(player, channel, Component.empty(), Component.text(text));
    }

    private static Client client(PlayerMock player, boolean admin) {
        final Client client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.hasRank(Rank.ADMIN)).thenReturn(admin);
        when(client.getGamer().getPlayer()).thenReturn(player);
        return client;
    }
}
