package me.mykindos.betterpvp.clans.clans.listeners;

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
import static org.mockito.Mockito.times;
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
        start();
    }

    private void start() {
        voidWorld = server.addSimpleWorld(BPvPWorld.VOID_WORLD_NAME);
        island = server.addSimpleWorld("island");
        player = server.addPlayer();
        when(placement.locate(eq(SPAWN), any())).thenReturn(CompletableFuture.completedFuture(spawn));
        when(placement.send(player, spawn)).thenReturn(CompletableFuture.completedFuture(true));

        listener = new VoidWorldListener(mock(ClientManager.class), mock(ClanManager.class), hold, placement);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void stand(World world, int seconds) {
        player.setLocation(new Location(world, 0.5, 1, 0.5));
        for (int second = 0; second < seconds; second++) {
            listener.sendStrandedToSpawn();
        }
    }

    @Test
    @DisplayName("a player nothing moves on is sent to the spawn after 15 seconds")
    void sentToSpawn() {
        stand(voidWorld, 14);
        verify(placement, never()).send(any(), any());

        stand(voidWorld, 1);
        verify(placement).send(player, spawn);
    }

    @Test
    @DisplayName("a player who could not be sent is tried again")
    void triedAgain() {
        when(placement.send(player, spawn)).thenReturn(CompletableFuture.completedFuture(false));

        stand(voidWorld, 30);

        verify(placement, times(2)).send(player, spawn);
    }

    @Test
    @DisplayName("the wait starts over for a player who left the void in between")
    void leavingStartsOver() {
        stand(voidWorld, 14);
        stand(island, 1);
        stand(voidWorld, 14);

        verify(placement, never()).locate(any(), any());
    }

    @Test
    @DisplayName("a player waiting out their respawn stays, and so does an operator")
    void heldPlayerAndOperatorStay() {
        when(hold.isHeld(player)).thenReturn(true);
        stand(voidWorld, 20);

        when(hold.isHeld(player)).thenReturn(false);
        player.setOp(true);
        stand(voidWorld, 20);

        verify(placement, never()).locate(any(), any());
    }

    @Test
    @DisplayName("on a server that starts on a map, the void keeps the players put in it")
    void otherDefaultWorld() {
        MockBukkit.unmock();
        server = MockBukkit.mock();
        server.addSimpleWorld("spawn");
        start();

        stand(voidWorld, 20);

        verify(placement, never()).locate(any(), any());
    }
}
