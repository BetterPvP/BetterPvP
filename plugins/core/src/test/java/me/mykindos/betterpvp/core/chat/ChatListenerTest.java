package me.mykindos.betterpvp.core.chat;

import io.papermc.paper.event.player.AsyncChatEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.channels.IChatChannel;
import me.mykindos.betterpvp.core.chat.channels.ServerChannelAudience;
import me.mykindos.betterpvp.core.chat.channels.ServerChatChannel;
import me.mykindos.betterpvp.core.chat.channels.events.PlayerChangeChatChannelEvent;
import me.mykindos.betterpvp.core.chat.events.ChatReceivedEvent;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.chat.ignore.IIgnoreService;
import me.mykindos.betterpvp.core.chat.network.NetworkChat;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.discord.DiscordConfig;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Chat from typing to reading: the server's own chat event is replaced by ours, the filtered message reaches the
 * channel's audience, ignored senders and players with chat off hear nothing, and what arrives carries the sender's
 * rank and server. Signs are filtered as one message.
 */
class ChatListenerTest {

    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final IFilterService filter = mock(IFilterService.class);
    private final IIgnoreService ignores = mock(IIgnoreService.class);
    private final NetworkChat networkChat = mock(NetworkChat.class);
    private final ServerChannelAudience serverAudience = mock(ServerChannelAudience.class);
    private ServerMock server;
    private PlayerMock sender;
    private PlayerMock reader;
    private Client senderClient;
    private Client readerClient;
    private ChatListener listener;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        sender = server.addPlayer("Sender");
        reader = server.addPlayer("Reader");
        senderClient = client(sender, "Sender");
        readerClient = client(reader, "Reader");
        final TypedConfig<DiscordConfig> discord = mock(TypedConfig.class);
        when(discord.get()).thenReturn(new DiscordConfig("", ""));
        when(filter.filterMessage(any(Component.class)))
                .thenAnswer(call -> CompletableFuture.completedFuture(call.getArgument(0)));
        listener = new ChatListener(mock(Core.class), clientManager, filter, ignores, networkChat, discord,
                serverAudience);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void typedChatBecomesOurOwnSentEvent() {
        final List<ChatSentEvent> sent = record(ChatSentEvent.class);
        when(senderClient.getGamer().getChatChannel()).thenReturn(ServerChatChannel.getInstance());
        final AsyncChatEvent typed = mock(AsyncChatEvent.class);
        when(typed.getPlayer()).thenReturn(sender);
        when(typed.message()).thenReturn(Component.text("hello", NamedTextColor.RED));

        async(() -> listener.onAsyncChat(typed));

        verify(typed).setCancelled(true);
        assertEquals(1, sent.size());
        assertSame(ServerChatChannel.getInstance(), sent.getFirst().getChannel());
        assertEquals(NamedTextColor.WHITE, sent.getFirst().getMessage().color(), "colours a player typed are dropped");
        assertEquals(UtilFormat.spoofNameForLunar("Sender") + ": ", plain(sent.getFirst().getPrefix()));
    }

    @Test
    void aSentMessageReachesEveryoneAroundOnServerChat() {
        final List<ChatReceivedEvent> received = record(ChatReceivedEvent.class);
        doReturn(List.of(sender, reader)).when(serverAudience).around(sender);
        final ChatSentEvent event = new ChatSentEvent(sender, ServerChatChannel.getInstance(), Component.text("S: "),
                Component.text("hi"));

        async(() -> listener.onFinishSendingChat(event));

        verify(networkChat).relay(any(), any(), any(), any());
        assertEquals(List.of(sender, reader), received.stream().map(ChatReceivedEvent::getTarget).toList());
        assertEquals("hi", plain(received.getFirst().getMessage()));
    }

    @Test
    void anotherChannelUsesItsOwnAudienceAndEachReaderCanGetTheirOwnRendering() {
        final List<ChatReceivedEvent> received = record(ChatReceivedEvent.class);
        final IChatChannel clan = mock(IChatChannel.class);
        when(clan.getChannel()).thenReturn(ChatChannel.CLAN);
        doReturn(List.of(reader)).when(clan).getAudience(sender);
        final ChatSentEvent event = new ChatSentEvent(sender, clan, Component.empty(), Component.text("hi"),
                target -> Component.text("hi " + target.getName()));

        async(() -> listener.onFinishSendingChat(event));

        assertEquals(1, received.size());
        assertEquals("hi Reader", plain(received.getFirst().getMessage()));
    }

    @Test
    void aCancelledMessageGoesNowhere() {
        final ChatSentEvent event = new ChatSentEvent(sender, ServerChatChannel.getInstance(), Component.empty(),
                Component.text("hi"));
        event.cancel("silenced");

        listener.onFinishSendingChat(event);

        verify(filter, never()).filterMessage(any(Component.class));
    }

    @Test
    void aReaderWhoIgnoresTheSenderGetsNothing() {
        when(ignores.isClientIgnored(readerClient, senderClient)).thenReturn(true);
        final ChatReceivedEvent event = received(ChatChannel.CLAN);

        listener.onChatFromIgnore(event);

        assertTrue(event.isCancelled());
    }

    @Test
    void aReaderWithChatOffMissesServerChatUnlessStaffSpeak() {
        doReturn(Optional.of(false)).when(readerClient).getProperty(ClientProperty.CHAT_ENABLED);

        final ChatReceivedEvent fromPlayer = received(ChatChannel.SERVER);
        listener.onChatDisabled(fromPlayer);
        assertTrue(fromPlayer.isCancelled());

        when(senderClient.hasRank(Rank.TRIAL_MOD)).thenReturn(true);
        final ChatReceivedEvent fromStaff = received(ChatChannel.SERVER);
        listener.onChatDisabled(fromStaff);
        assertFalse(fromStaff.isCancelled());

        final ChatReceivedEvent clanChat = received(ChatChannel.CLAN);
        when(senderClient.hasRank(Rank.TRIAL_MOD)).thenReturn(false);
        listener.onChatDisabled(clanChat);
        assertFalse(clanChat.isCancelled(), "turning chat off only mutes server chat");
    }

    @Test
    void serverChatArrivesWithTheSendersRankAndServer() {
        doReturn(Component.text("[Admin] ")).when(senderClient).getTag(true);
        doReturn(Optional.of("https://example.invalid/stream")).when(senderClient)
                .getProperty(ClientProperty.MEDIA_CHANNEL);
        final ChatReceivedEvent event = received(ChatChannel.SERVER);
        event.setServer("Clans-2");

        listener.onChatReceived(event);

        final Component shown = reader.nextComponentMessage();
        assertEquals("Clans-2 [Admin] Sender: hi", plain(shown));
    }

    @Test
    void otherChannelsArriveWithoutARank() {
        listener.onChatReceived(received(ChatChannel.CLAN));

        assertEquals("Sender: hi", plain(reader.nextComponentMessage()));
    }

    @Test
    void aCancelledReceiptShowsNothing() {
        final ChatReceivedEvent event = received(ChatChannel.CLAN);
        event.setCancelled(true);

        listener.onChatReceived(event);

        assertNull(reader.nextComponentMessage());
    }

    @Test
    void switchingToServerChatUsesTheServerChannel() {
        final PlayerChangeChatChannelEvent toServer = new PlayerChangeChatChannelEvent(mock(Gamer.class),
                ChatChannel.SERVER);
        final PlayerChangeChatChannelEvent toClan = new PlayerChangeChatChannelEvent(mock(Gamer.class),
                ChatChannel.CLAN);

        listener.onChangeChatChannel(toServer);
        listener.onChangeChatChannel(toClan);

        assertSame(ServerChatChannel.getInstance(), toServer.getNewChannel());
        assertNull(toClan.getNewChannel());
    }

    @Test
    void aSignWithAFilteredWordIsWipedAndAllItsLinesAreCheckedTogether() {
        final Block block = server.addSimpleWorld("world").getBlockAt(new Location(null, 0, 64, 0));
        block.setType(Material.OAK_SIGN);
        final Sign sign = (Sign) block.getState();
        sign.getSide(Side.FRONT).line(0, Component.text("da"));
        sign.update(true, false);
        when(filter.isFiltered(anyString())).thenAnswer(call ->
                CompletableFuture.completedFuture(call.<String>getArgument(0).contains("bad")));
        final List<Component> lines = List.of(Component.text("ba"), Component.text("d"), Component.empty(),
                Component.empty());

        listener.onSignEdit(new SignChangeEvent(block, sender, new ArrayList<>(lines), Side.FRONT));
        assertEquals("da", plain(((Sign) block.getState()).getSide(Side.FRONT).line(0)), "\" ba d\" isn't caught");

        final List<Component> filtered = List.of(Component.text("so bad"), Component.empty(), Component.empty(),
                Component.empty());
        listener.onSignEdit(new SignChangeEvent(block, sender, new ArrayList<>(filtered), Side.FRONT));
        assertEquals("", plain(((Sign) block.getState()).getSide(Side.FRONT).line(0)));
    }

    private ChatReceivedEvent received(ChatChannel channel) {
        return new ChatReceivedEvent(sender, senderClient, reader, channel, Component.text("Sender: "),
                Component.text("hi"));
    }

    private Client client(PlayerMock player, String name) {
        final Client client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.getName()).thenReturn(name);
        doReturn(Component.empty()).when(client).getTag(true);
        doReturn(Optional.of(true)).when(client).getProperty(ClientProperty.CHAT_ENABLED);
        doReturn(Optional.empty()).when(client).getProperty(ClientProperty.MEDIA_CHANNEL);
        when(clientManager.search().online(player)).thenReturn(client);
        return client;
    }

    private <E extends Event> List<E> record(Class<E> type) {
        final List<E> events = new ArrayList<>();
        server.getPluginManager().registerEvent(type, mock(Listener.class),
                EventPriority.MONITOR, (l, e) -> {
                    if (type.isInstance(e)) events.add(type.cast(e));
                }, MockBukkit.createMockPlugin());
        return events;
    }

    // Chat events are asynchronous, so they're fired off the main thread as the server would
    private static void async(Runnable task) {
        CompletableFuture.runAsync(task).join();
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
