package me.mykindos.betterpvp.core.chat;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.server.ServerMessage;
import me.mykindos.betterpvp.core.framework.server.events.ServerMessageReceivedEvent;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Admin chat that arrives from the network: a message to staff reaches every helper, and a player who wrote it sees
 * their own copy, while a direct message also reaches its player and remembers who to reply to. Messages missing who
 * sent them, or naming someone unknown, go nowhere.
 */
class AdminChatListenerTest {

    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private ServerMock server;
    private PlayerMock player;
    private PlayerMock helper;
    private Client playerClient;
    private Client helperClient;
    private AdminChatListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer("Player");
        helper = server.addPlayer("Helper");
        playerClient = client(player, Rank.PLAYER);
        helperClient = client(helper, Rank.HELPER);
        when(clientManager.getOnline()).thenReturn(Set.of(playerClient, helperClient));
        // A mocked plugin is never enabled, so its tasks run straight away
        listener = new AdminChatListener(mock(Core.class), clientManager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aPlayersMessageToStaffReachesStaffAndTheyKeepACopy() {
        listener.onMessageReceived(event("AdminMessage", player, null, "help me"));

        final ArgumentCaptor<Component> toStaff = ArgumentCaptor.forClass(Component.class);
        verify(clientManager).sendMessageToRank(isNull(), toStaff.capture(), eq(Rank.HELPER));
        assertEquals("Clans-1 " + UtilFormat.spoofNameForLunar("Player") + " help me", plain(toStaff.getValue()));
        assertEquals("Clans-1 " + UtilFormat.spoofNameForLunar("Player") + " help me",
                plain(player.nextComponentMessage()));
        assertNotNull(player.nextComponentMessage(), "told it was received");
    }

    @Test
    void staffWritingToStaffGetNoSeparateCopy() {
        listener.onMessageReceived(event("AdminMessage", helper, null, "on it"));

        verify(clientManager).sendMessageToRank(isNull(), any(Component.class), eq(Rank.HELPER));
        assertNull(helper.nextComponentMessage());
    }

    @Test
    void aDirectMessageReachesItsPlayerAndStaff() {
        listener.onMessageReceived(event("AdminDirectMessage", helper, player, "please stop"));

        final ArgumentCaptor<Component> toStaff = ArgumentCaptor.forClass(Component.class);
        verify(clientManager).sendMessageToRank(eq(""), toStaff.capture(), eq(Rank.HELPER));
        assertEquals(UtilFormat.spoofNameForLunar("Helper") + " -> Player please stop", plain(toStaff.getValue()));
        assertEquals(UtilFormat.spoofNameForLunar("Helper") + " -> Player please stop",
                plain(player.nextComponentMessage()));
        verify(playerClient.getGamer()).setLastAdminMessenger(helperClient.getUuid());
    }

    @Test
    void messagesMissingTheirSenderOrForSomeoneUnknownGoNowhere() {
        listener.onMessageReceived(new ServerMessageReceivedEvent("x", ServerMessage.builder().message("m").build()));
        listener.onMessageReceived(new ServerMessageReceivedEvent("x",
                ServerMessage.builder().channel("AdminMessage").message("m").build()));
        listener.onMessageReceived(new ServerMessageReceivedEvent("x",
                ServerMessage.builder().channel("AdminMessage").metadata("label", "Clans-1").message("m").build()));
        listener.onMessageReceived(new ServerMessageReceivedEvent("x",
                ServerMessage.builder().channel("AdminDirectMessage").message("m").build()));
        listener.onMessageReceived(new ServerMessageReceivedEvent("x", ServerMessage.builder()
                .channel("AdminDirectMessage").metadata("sender", player.getUniqueId().toString()).message("m")
                .build()));
        listener.onMessageReceived(new ServerMessageReceivedEvent("x",
                ServerMessage.builder().channel("Other").message("m").build()));

        final UUID stranger = UUID.randomUUID();
        final SearchEngineBase<Client> search = clientManager.search();
        doReturn(CompletableFuture.completedFuture(Optional.empty())).when(search).offline(stranger);
        listener.onMessageReceived(new ServerMessageReceivedEvent("x", ServerMessage.builder().channel("AdminMessage")
                .metadata("sender", stranger.toString()).message("m").build()));
        listener.onMessageReceived(new ServerMessageReceivedEvent("x", ServerMessage.builder()
                .channel("AdminDirectMessage").metadata("sender", helper.getUniqueId().toString())
                .metadata("target", stranger.toString()).message("m").build()));

        verify(clientManager, never()).sendMessageToRank(any(), any(Component.class), any());
        verify(clientManager, never()).sendMessageToRank(anyString(), any(Component.class), any());
    }

    private static ServerMessageReceivedEvent event(String channel, PlayerMock sender, PlayerMock target,
                                                    String text) {
        final HashMap<String, String> metadata = new HashMap<>();
        metadata.put("sender", sender.getUniqueId().toString());
        metadata.put("label", "Clans-1");
        if (target != null) {
            metadata.put("target", target.getUniqueId().toString());
        }
        return new ServerMessageReceivedEvent(channel, ServerMessage.builder().channel(channel).message(text)
                .metadata(metadata).build());
    }

    private Client client(PlayerMock player, Rank rank) {
        final Client client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.getName()).thenReturn(player.getName());
        when(client.getRank()).thenReturn(rank);
        when(client.getUuid()).thenReturn(player.getUniqueId().toString());
        when(client.getUniqueId()).thenReturn(player.getUniqueId());
        when(client.hasRank(Rank.HELPER)).thenReturn(rank.getId() >= Rank.HELPER.getId());
        when(client.getGamer().getPlayer()).thenReturn(player);
        final SearchEngineBase<Client> search = clientManager.search();
        doReturn(CompletableFuture.completedFuture(Optional.of(client))).when(search).offline(player.getUniqueId());
        doReturn(Optional.of(client)).when(search).online(player.getUniqueId());
        return client;
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
