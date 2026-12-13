package me.mykindos.betterpvp.core.world.zone;

import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The zone listeners")
class ZoneListenersTest {

    private final ZoneManager zones = mock(ZoneManager.class);
    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("zoned");
        player = server.addPlayer();
        when(zones.isActive()).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Nested
    @DisplayName("tracking which zone a player is in")
    class Tracking {

        private final ZoneListener listener = new ZoneListener(zones);

        @Test
        @DisplayName("moving to another block, teleporting and respawning update the player's zone")
        void updates() {
            final Location from = new Location(world, 0, 64, 0);
            final Location to = new Location(world, 1, 64, 0);
            listener.onMove(new PlayerMoveEvent(player, from, to));
            verify(zones).updateZone(player, to);

            final Location away = new Location(world, 50, 64, 50);
            listener.onTeleport(new PlayerTeleportEvent(player, from, away));
            verify(zones).updateZone(player, away);

            final PlayerRespawnEvent respawn = mock(PlayerRespawnEvent.class);
            final Location bed = new Location(world, -20, 70, 3);
            when(respawn.getPlayer()).thenReturn(player);
            when(respawn.getRespawnLocation()).thenReturn(bed);
            listener.onRespawn(respawn);
            verify(zones).updateZone(player, bed);
        }

        @Test
        @DisplayName("turning on the spot doesn't update the zone")
        void lookingAround() {
            final Location from = new Location(world, 0.2, 64, 0.2);
            final Location to = new Location(world, 0.8, 64, 0.8, 90, 0);

            listener.onMove(new PlayerMoveEvent(player, from, to));

            verify(zones, never()).updateZone(any(), any());
        }

        @Test
        @DisplayName("a player joining is placed in their zone, and one leaving is cleared")
        void joinAndQuit() {
            final ClientJoinEvent join = mock(ClientJoinEvent.class, RETURNS_DEEP_STUBS);
            when(join.getClient().getGamer().getPlayer()).thenReturn(player);
            listener.onJoin(join);
            verify(zones).updateZone(player, player.getLocation());

            final PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
            when(quit.getPlayer()).thenReturn(player);
            listener.onQuit(quit);
            verify(zones).clear(player);
        }

        @Test
        @DisplayName("nothing is tracked while zones are switched off, or for a join without a player")
        void inactive() {
            final ClientJoinEvent offline = mock(ClientJoinEvent.class, RETURNS_DEEP_STUBS);
            when(offline.getClient().getGamer().getPlayer()).thenReturn(null);
            listener.onJoin(offline);

            when(zones.isActive()).thenReturn(false);
            listener.onTeleport(new PlayerTeleportEvent(player, new Location(world, 0, 64, 0),
                    new Location(world, 9, 64, 9)));

            verify(zones, never()).updateZone(any(), any());
        }
    }

    @Nested
    @DisplayName("guarding blocks in zones")
    class Guarding {

        private final ZoneInteractionListener listener = new ZoneInteractionListener(zones);
        private Block block;

        @BeforeEach
        void block() {
            block = world.getBlockAt(3, 64, 3);
            block.setType(Material.CHEST);
        }

        @Test
        @DisplayName("a zone that denies breaking or placing cancels it")
        void denied() {
            when(zones.queryAccess(player, block.getLocation(), ZoneInteraction.BREAK, block))
                    .thenReturn(Event.Result.DENY);
            when(zones.queryAccess(player, block.getLocation(), ZoneInteraction.PLACE, block))
                    .thenReturn(Event.Result.DENY);

            final BlockBreakEvent broken = new BlockBreakEvent(block, player);
            listener.onBreak(broken);
            final BlockPlaceEvent placed = place();
            listener.onPlace(placed);

            assertTrue(broken.isCancelled());
            verify(placed).setCancelled(true);
        }

        @Test
        @DisplayName("a zone that allows it, or has no opinion, lets it happen")
        void allowed() {
            when(zones.queryAccess(player, block.getLocation(), ZoneInteraction.BREAK, block))
                    .thenReturn(Event.Result.ALLOW);
            when(zones.queryAccess(player, block.getLocation(), ZoneInteraction.PLACE, block))
                    .thenReturn(Event.Result.DEFAULT);

            final BlockBreakEvent broken = new BlockBreakEvent(block, player);
            listener.onBreak(broken);
            final BlockPlaceEvent placed = place();
            listener.onPlace(placed);

            assertFalse(broken.isCancelled());
            verify(placed, never()).setCancelled(true);
        }

        @Test
        @DisplayName("a denied main-hand block click stops the block being used")
        void deniedClick() {
            when(zones.queryAccess(player, block.getLocation(), ZoneInteraction.INTERACT, block))
                    .thenReturn(Event.Result.DENY);

            final PlayerInteractEvent click = click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.HAND, block);
            listener.onInteract(click);

            assertEquals(Event.Result.DENY, click.useInteractedBlock());
        }

        @Test
        @DisplayName("off-hand clicks, air clicks and clicks already denied aren't asked about")
        void clicksNotAsked() {
            listener.onInteract(click(Action.RIGHT_CLICK_BLOCK, EquipmentSlot.OFF_HAND, block));
            listener.onInteract(click(Action.RIGHT_CLICK_AIR, EquipmentSlot.HAND, null));
            listener.onInteract(click(Action.PHYSICAL, EquipmentSlot.HAND, block));
            final PlayerInteractEvent alreadyDenied = click(Action.LEFT_CLICK_BLOCK, EquipmentSlot.HAND, block);
            alreadyDenied.setUseInteractedBlock(Event.Result.DENY);
            listener.onInteract(alreadyDenied);

            verify(zones, never()).queryAccess(any(), any(), any(ZoneInteraction.class), any());
        }

        @Test
        @DisplayName("nothing is guarded while zones are switched off")
        void inactive() {
            when(zones.isActive()).thenReturn(false);

            final BlockBreakEvent broken = new BlockBreakEvent(block, player);
            listener.onBreak(broken);

            assertFalse(broken.isCancelled());
            verify(zones, never()).queryAccess(any(), any(), any(ZoneInteraction.class), any());
        }

        private BlockPlaceEvent place() {
            final BlockPlaceEvent placed = mock(BlockPlaceEvent.class);
            when(placed.getPlayer()).thenReturn(player);
            when(placed.getBlock()).thenReturn(block);
            return placed;
        }

        private PlayerInteractEvent click(Action action, EquipmentSlot hand, Block clicked) {
            return new PlayerInteractEvent(player, action, null, clicked, BlockFace.UP, hand);
        }
    }
}
