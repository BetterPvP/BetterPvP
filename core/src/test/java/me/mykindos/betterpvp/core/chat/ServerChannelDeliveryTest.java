package me.mykindos.betterpvp.core.chat;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.channels.ServerChannelAudience;
import me.mykindos.betterpvp.core.chat.channels.ServerChatChannel;
import me.mykindos.betterpvp.core.chat.events.ChatReceivedEvent;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.chat.ignore.IIgnoreService;
import me.mykindos.betterpvp.core.chat.network.NetworkChat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A message on the server channel reaches whoever {@link ServerChannelAudience} reports as present with the sender.
 */
class ServerChannelDeliveryTest {

    private final List<Player> received = new CopyOnWriteArrayList<>();
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onReceived(ChatReceivedEvent event) {
                received.add(event.getTarget());
            }
        }, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aServerChannelMessageReachesThePlayersPresentWithTheSender() throws InterruptedException {
        final PlayerMock sender = server.addPlayer();
        final PlayerMock near = server.addPlayer();
        server.addPlayer();
        final ServerChannelAudience audience = mock(ServerChannelAudience.class);
        when(audience.around(sender)).thenAnswer(call -> List.of(sender, near));
        final IFilterService filter = mock(IFilterService.class);
        when(filter.filterMessage(any(Component.class)))
                .thenAnswer(call -> CompletableFuture.completedFuture(call.getArgument(0)));
        when(filter.filterMessage(anyString()))
                .thenAnswer(call -> CompletableFuture.completedFuture(call.getArgument(0)));
        final ChatListener listener = new ChatListener(mock(Core.class), mock(ClientManager.class, RETURNS_DEEP_STUBS),
                filter, mock(IIgnoreService.class), mock(NetworkChat.class), mock(TypedConfig.class), audience);
        final ChatSentEvent sent = new ChatSentEvent(sender, ServerChatChannel.getInstance(), Component.empty(),
                Component.text("hello"));

        // Chat is delivered off the main thread, as it is on a server
        final Thread chat = new Thread(() -> listener.onFinishSendingChat(sent));
        chat.start();
        chat.join();

        assertEquals(Set.of(sender, near), received.stream().collect(Collectors.toSet()));
    }
}
