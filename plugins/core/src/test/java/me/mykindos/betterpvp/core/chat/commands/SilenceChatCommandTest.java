package me.mykindos.betterpvp.core.chat.commands;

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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * While chat is silenced only moderators can speak, and running the command again lifts it.
 */
class SilenceChatCommandTest {

    private final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private PlayerMock player;
    private PlayerMock moderator;
    private SilenceChatCommand command;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        player = server.addPlayer();
        moderator = server.addPlayer();
        final Client moderatorClient = mock(Client.class);
        when(moderatorClient.hasRank(Rank.TRIAL_MOD)).thenReturn(true);
        when(clientManager.search().online(player)).thenReturn(mock(Client.class));
        when(clientManager.search().online(moderator)).thenReturn(moderatorClient);
        command = new SilenceChatCommand(clientManager);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void onlyModeratorsSpeakWhileChatIsSilenced() {
        command.execute(moderator, null);

        final ChatSentEvent fromPlayer = said(player);
        final ChatSentEvent fromModerator = said(moderator);
        command.onChatSent(fromPlayer);
        command.onChatSent(fromModerator);

        assertTrue(fromPlayer.isCancelled());
        assertFalse(fromModerator.isCancelled());
        assertNotNull(player.nextComponentMessage(), "told everyone chat was silenced");
    }

    @Test
    void runningItAgainLiftsTheSilence() {
        command.execute(moderator, null);
        command.execute(moderator, null);

        final ChatSentEvent fromPlayer = said(player);
        command.onChatSent(fromPlayer);

        assertFalse(fromPlayer.isCancelled());
    }

    private static ChatSentEvent said(PlayerMock player) {
        return new ChatSentEvent(player, ServerChatChannel.getInstance(), Component.empty(), Component.text("hi"));
    }
}
