package me.mykindos.betterpvp.core.client.gamer;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.channels.ChatChannel;
import me.mykindos.betterpvp.core.chat.channels.ServerChatChannel;
import me.mykindos.betterpvp.core.chat.channels.events.PlayerChangeChatChannelEvent;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.combat.offhand.OffhandExecutor;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerPropertyUpdateEvent;
import me.mykindos.betterpvp.core.framework.sidebar.Sidebar;
import me.mykindos.betterpvp.core.utilities.model.display.actionbar.ActionBar;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A player's per-server state: the combat timer, blocking, PvP protection, displays and chat channel.
 */
class GamerTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final List<Object> events = new ArrayList<>();
    private PlayerMock player;
    private Gamer gamer;
    private Gamer offline;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        server.getPluginManager().registerEvents(new Recorder(), MockBukkit.createMockPlugin());
        player = server.addPlayer();
        gamer = new Gamer(1, player.getUniqueId().toString());
        offline = new Gamer(2, UUID.randomUUID().toString());
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Taking damage puts a player in combat for 15 seconds, counting down")
    void combatLastsFifteenSeconds() {
        assertFalse(gamer.isInCombat());
        assertEquals(0L, gamer.getRemainingCombatMillis());

        gamer.setLastDamaged(System.currentTimeMillis() - 5_000);

        assertTrue(gamer.isInCombat());
        final long remaining = gamer.getRemainingCombatMillis();
        assertTrue(remaining > 9_000 && remaining <= 10_000, String.valueOf(remaining));
    }

    @Test
    @DisplayName("Damage in the 10 seconds after a death doesn't put the player back in combat")
    void noCombatRightAfterDeath() {
        gamer.setLastDeath(System.currentTimeMillis());

        gamer.setLastDamaged(System.currentTimeMillis());

        assertFalse(gamer.isInCombat());
        assertEquals(-1, gamer.getLastDamaged());
    }

    @Test
    @DisplayName("A player who can't block counts as holding right click for 250 ms after their last block")
    void rightClickGracePeriod() {
        // MockBukkit has no item use durations, so whether the held items can block is stubbed
        final Gamer holding = Mockito.spy(gamer);
        Mockito.doReturn(false).when(holding).canBlock();
        assertFalse(holding.isHoldingRightClick());
        assertEquals(-1, holding.timeSinceLastBlock());

        holding.setLastBlock(System.currentTimeMillis());
        assertTrue(holding.isHoldingRightClick());

        holding.setLastBlock(System.currentTimeMillis() - 1_000);
        assertFalse(holding.isHoldingRightClick());
    }

    @Test
    @DisplayName("A player who isn't on this server can't block or hold right click")
    void anOfflinePlayerNeverBlocks() {
        offline.setLastBlock(System.currentTimeMillis());

        assertFalse(offline.isHoldingRightClick());
        assertFalse(offline.canBlock());
    }

    @Test
    @DisplayName("Remaining PvP protection loses the time since the player was last safe")
    void protectionCountsDown() {
        gamer.saveProperty(GamerProperty.REMAINING_PVP_PROTECTION, 60_000L);
        gamer.setLastSafe(System.currentTimeMillis() - 10_000);

        gamer.updateRemainingProtection();

        final long left = gamer.getLongProperty(GamerProperty.REMAINING_PVP_PROTECTION);
        assertTrue(left <= 50_000 && left > 49_000, String.valueOf(left));
        final GamerPropertyUpdateEvent event = (GamerPropertyUpdateEvent) events.getLast();
        assertEquals(GamerProperty.REMAINING_PVP_PROTECTION.name(), event.getProperty());
    }

    @Test
    @DisplayName("Balance is the BALANCE property, 0 until set")
    void balance() {
        assertEquals(0, gamer.getBalance());

        gamer.saveProperty(GamerProperty.BALANCE, 250);

        assertEquals(250, gamer.getBalance());
    }

    @Test
    @DisplayName("Movement counts for 100 ms, and the setters stamp the current time")
    void timestamps() {
        gamer.setLastMovementNow();
        gamer.setLastSafeNow();
        gamer.setLastTipNow();

        assertTrue(gamer.isMoving());
        assertTrue(gamer.getLastSafe() > 0 && gamer.getLastTip() > 0);
        gamer.setLastMovement(System.currentTimeMillis() - 500);
        assertFalse(gamer.isMoving());
    }

    @Test
    @DisplayName("An action bar override replaces the base one while it is pushed, and the newest wins a tie")
    void actionBarOverrides() {
        assertSame(gamer.getActionBar(), gamer.getDisplayedActionBar());
        final ActionBar low = new ActionBar();
        final ActionBar high = new ActionBar();
        final ActionBar tie = new ActionBar();

        gamer.getActionBarOverrides().push(1, low);
        gamer.getActionBarOverrides().push(5, high);
        assertSame(high, gamer.getDisplayedActionBar());

        gamer.getActionBarOverrides().push(5, tie);
        assertSame(tie, gamer.getDisplayedActionBar());

        gamer.getActionBarOverrides().remove(tie);
        gamer.getActionBarOverrides().remove(high);
        assertSame(low, gamer.getDisplayedActionBar());
    }

    @Test
    @DisplayName("Offhand executors are kept highest priority first, and a slot holds one")
    void offhandExecutorsByPriority() {
        final OffhandExecutor first = mock(OffhandExecutor.class);
        final OffhandExecutor second = mock(OffhandExecutor.class);
        final OffhandExecutor replacement = mock(OffhandExecutor.class);

        gamer.setOffhandExecutor(1, first);
        gamer.setOffhandExecutor(10, second);
        gamer.setOffhandExecutor(1, replacement);

        assertEquals(List.of(second, replacement), List.copyOf(gamer.getOffhandExecutors().values()));
        gamer.removeOffhandExecutor(10);
        assertEquals(List.of(replacement), List.copyOf(gamer.getOffhandExecutors().values()));
    }

    @Test
    @DisplayName("A new sidebar closes the open one for the player, and a closed one isn't closed again")
    void replacingTheSidebarClosesTheOldOne() {
        final Sidebar open = mock(Sidebar.class);
        final Sidebar closed = mock(Sidebar.class);
        when(closed.closed()).thenReturn(true);

        gamer.setSidebar(open);
        gamer.setSidebar(closed);
        verify(open).removePlayer(player);
        verify(open).close();

        gamer.setSidebar(null);
        verify(closed, never()).close();
        assertNull(gamer.getSidebar());
    }

    @Test
    @DisplayName("Switching chat channel with nothing to pick the new one leaves the player on the server channel")
    void anUnhandledChannelSwitchFallsBackToServerChat() {
        gamer.setChatChannel(ChatChannel.CLAN);

        assertSame(ServerChatChannel.getInstance(), gamer.getChatChannel());
        assertTrue(events.stream().anyMatch(PlayerChangeChatChannelEvent.class::isInstance));
    }

    @Test
    @DisplayName("A cancelled switch keeps the channel, and an offline player's channel doesn't change")
    void cancelledOrOfflineSwitchesKeepTheChannel() {
        cancelSwitches = true;
        gamer.setChatChannel(ChatChannel.CLAN);
        offline.setChatChannel(ChatChannel.CLAN);

        assertSame(ServerChatChannel.getInstance(), gamer.getChatChannel());
        assertSame(ServerChatChannel.getInstance(), offline.getChatChannel());
        assertFalse(offline.isOnline());
        assertTrue(gamer.isOnline());
    }

    private boolean cancelSwitches;

    public class Recorder implements Listener {

        @EventHandler
        public void onProperty(GamerPropertyUpdateEvent event) {
            events.add(event);
        }

        @EventHandler
        public void onChannel(PlayerChangeChatChannelEvent event) {
            events.add(event);
            event.setCancelled(cancelSwitches);
        }
    }
}
