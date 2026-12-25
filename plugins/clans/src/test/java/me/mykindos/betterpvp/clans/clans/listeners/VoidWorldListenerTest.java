package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.fatigue.RespawnHoldService;
import me.mykindos.betterpvp.clans.world.spawn.Spawn;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.SiteHandle;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Players left in the void")
class VoidWorldListenerTest {

    private static final SiteKey SPAWN = SiteKey.of(Spawn.SITE_ID);

    private final RespawnHoldService hold = mock(RespawnHoldService.class);
    private final Placement placement = mock(Placement.class);
    private final SiteHandle spawn = new SiteHandle(UUID.randomUUID(), SPAWN, "spawn-1", "spawn");

    private ServerMock server;
    private World voidWorld;
    private World island;
    private PlayerMock player;
    private VoidWorldListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        voidWorld = server.addSimpleWorld(BPvPWorld.VOID_WORLD_NAME);
        island = server.addSimpleWorld("island");
        player = server.addPlayer();
        when(placement.locate(eq(SPAWN), any())).thenReturn(CompletableFuture.completedFuture(spawn));
        when(placement.send(player, spawn)).thenReturn(CompletableFuture.completedFuture(true));

        final Clans clans = mock(Clans.class);
        when(clans.isEnabled()).thenReturn(true);
        listener = new VoidWorldListener(clans, mock(ClientManager.class), mock(ClanManager.class), hold, placement);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void moveTo(World world) {
        final Location from = player.getLocation();
        final Location to = new Location(world, 0.5, 1, 0.5);
        player.setLocation(to);
        listener.onTeleport(new PlayerTeleportEvent(player, from, to));
    }

    @Test
    @DisplayName("a player whose world closed under them is sent to the spawn")
    void sentToSpawn() {
        moveTo(voidWorld);
        server.getScheduler().performTicks(20);

        verify(placement).send(player, spawn);
    }

    @Test
    @DisplayName("a player waiting out their respawn stays")
    void heldPlayerStays() {
        when(hold.isHeld(player)).thenReturn(true);

        moveTo(voidWorld);
        server.getScheduler().performTicks(20);

        verify(placement, never()).locate(any(), any());
    }

    @Test
    @DisplayName("a player who has moved on by then is left alone, and so is an operator")
    void movedOnOrOperator() {
        moveTo(voidWorld);
        moveTo(island);
        server.getScheduler().performTicks(20);

        player.setOp(true);
        moveTo(voidWorld);
        server.getScheduler().performTicks(20);

        verify(placement, never()).locate(any(), any());
    }
}
