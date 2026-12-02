package me.mykindos.betterpvp.game.framework.module.powerup.impl;

import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.game.GamePlugin;
import me.mykindos.betterpvp.game.framework.model.setting.hotbar.HotBarLayoutManager;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Firework;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A restock point: stepping on it gives a player back their saved hotbar, counts the restock, and puts the point to
 * rest for a minute. A restock that can't apply the layout leaves the point up.
 */
@DisplayName("A restock point")
class RestockTest {

    private final HotBarLayoutManager layouts = mock(HotBarLayoutManager.class);
    private final StatManager stats = mock(StatManager.class);
    /** The block the point sits on, which is all of the world the rules read. */
    private final AtomicReference<Material> pedestal = new AtomicReference<>(Material.STONE);
    /** Held here, since a location only keeps its world weakly. */
    private World world;
    private ServerMock server;
    private Restock restock;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        // The point's display and fireworks need entities MockBukkit doesn't fully implement, so the world is a stand-in
        world = mock(World.class);
        final Block above = mock(Block.class);
        final Block below = mock(Block.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(above);
        when(world.getBlockAt(any(Location.class))).thenReturn(above);
        when(above.getRelative(BlockFace.DOWN)).thenReturn(below);
        doAnswer(call -> {
            pedestal.set(call.getArgument(0));
            return null;
        }).when(below).setType(any(Material.class));
        when(world.spawn(any(Location.class), eq(BlockDisplay.class), any(Consumer.class))).thenReturn(mock(BlockDisplay.class));
        final Firework firework = mock(Firework.class);
        when(firework.getFireworkMeta()).thenReturn(mock(FireworkMeta.class));
        when(firework.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(world.spawn(any(Location.class), eq(Firework.class))).thenReturn(firework);

        final GamePlugin plugin = mock(GamePlugin.class);
        when(plugin.isEnabled()).thenReturn(true);
        restock = new Restock(new Location(world, 5, 65, 5), plugin, layouts, mock(ClientManager.class, RETURNS_DEEP_STUBS),
                stats);
        restock.activate();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is up on a gold block when activated")
    void isUpOnGold() {
        assertTrue(restock.isEnabled());
        assertEquals(Material.GOLD_BLOCK, pedestal.get());
    }

    @Test
    @DisplayName("used, it gives back the player's saved hotbar and counts the restock")
    void usedItRestocks() {
        final PlayerMock player = server.addPlayer();

        restock.use(player);

        verify(layouts).applyPlayerLayout(player);
        verify(stats).incrementGameMapStat(eq(player.getUniqueId()), any(), eq(1L));
    }

    @Test
    @DisplayName("used, it rests on iron for a minute and then comes back")
    void usedItRestsForAMinute() {
        restock.use(server.addPlayer());
        assertFalse(restock.isEnabled());
        assertEquals(Material.IRON_BLOCK, pedestal.get());

        server.getScheduler().performTicks(60 * 20 - 1);
        assertFalse(restock.isEnabled());

        server.getScheduler().performTicks(1);
        assertTrue(restock.isEnabled());
        assertEquals(Material.GOLD_BLOCK, pedestal.get());
    }

    @Test
    @DisplayName("a restock that can't apply the layout leaves the point up and counts nothing")
    void aFailedRestockLeavesItUp() {
        final PlayerMock player = server.addPlayer();
        doThrow(new IllegalStateException("no build")).when(layouts).applyPlayerLayout(player);

        restock.use(player);

        assertTrue(restock.isEnabled());
        verify(stats, never()).incrementGameMapStat(any(), any(), anyLong());
    }

    @Test
    @DisplayName("torn down, it leaves iron and doesn't come back")
    void tornDownItStaysDown() {
        restock.use(server.addPlayer());

        restock.tearDown();
        server.getScheduler().performTicks(60 * 20);

        assertFalse(restock.isEnabled());
        assertEquals(Material.IRON_BLOCK, pedestal.get());
    }

}
