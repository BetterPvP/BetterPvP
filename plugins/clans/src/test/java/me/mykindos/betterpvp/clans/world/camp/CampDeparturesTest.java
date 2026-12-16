package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.events.ClanKickMemberEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanMemberRemovedElsewhereEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberLeaveClanEvent;
import me.mykindos.betterpvp.clans.world.spawn.Spawn;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.SiteHandle;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Leaving a camp that is no longer yours")
class CampDeparturesTest {

    private static final long CLAN = 9;
    private static final SiteKey MAIN_SPAWN = SiteKey.of(Spawn.SITE_ID);

    private final SiteInstances instances = mock(SiteInstances.class);
    private final Placement placement = mock(Placement.class);
    private final Clan clan = mock(Clan.class);
    private final World camp = world("camps/9");
    private final World island = world("islands/1");
    private final SiteInstance campInstance =
            new SiteInstance(UUID.randomUUID(), Camps.keyFor(CLAN), "camps/9", SiteInstance.State.READY);
    private final SiteHandle spawn = new SiteHandle(UUID.randomUUID(), MAIN_SPAWN, "spawn-1", "spawn");

    private MockedStatic<Bukkit> bukkit;
    private CampDepartures departures;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld("camps/9")).thenReturn(camp);
        when(clan.getId()).thenReturn(CLAN);
        when(instances.byWorld(any())).thenReturn(Optional.empty());
        when(instances.byWorld("camps/9")).thenReturn(Optional.of(campInstance));
        doReturn(CompletableFuture.completedFuture(spawn)).when(placement).locate(eq(MAIN_SPAWN), any());
        doReturn(CompletableFuture.completedFuture(true)).when(placement).send(any(), any());
        departures = new CampDepartures(instances, placement);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private static World world(String name) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        return world;
    }

    private static Player playerIn(World world) {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Member");
        when(player.getWorld()).thenReturn(world);
        return player;
    }

    @Test
    @DisplayName("a member who leaves the clan while in its camp is sent to spawn")
    void leavingInTheCampGoesToSpawn() {
        final Player member = playerIn(camp);

        departures.onLeave(new MemberLeaveClanEvent(member, clan));

        verify(placement).send(member, spawn);
    }

    @Test
    @DisplayName("a member who leaves from anywhere else stays where they are")
    void leavingElsewhereMovesNobody() {
        final Player member = playerIn(island);

        departures.onLeave(new MemberLeaveClanEvent(member, clan));
        departures.onRemovedElsewhere(new ClanMemberRemovedElsewhereEvent(clan, member));

        verify(placement, never()).send(any(), any());
    }

    @Test
    @DisplayName("a member kicked while in the camp is sent to spawn, and the one kicking them is not")
    void aKickedMemberGoesToSpawn() {
        final Player leader = playerIn(camp);
        final Player kicked = playerIn(camp);
        final Client target = mock(Client.class);
        final UUID kickedId = kicked.getUniqueId();
        when(target.getUniqueId()).thenReturn(kickedId);
        bukkit.when(() -> Bukkit.getPlayer(kickedId)).thenReturn(kicked);

        departures.onKick(new ClanKickMemberEvent(leader, clan, target));

        verify(placement).send(kicked, spawn);
        verify(placement, never()).send(eq(leader), any());
    }

    @Test
    @DisplayName("a kick made on another server sends the member out of the camp here")
    void aKickElsewhereGoesToSpawn() {
        final Player kicked = playerIn(camp);

        departures.onRemovedElsewhere(new ClanMemberRemovedElsewhereEvent(clan, kicked));

        verify(placement).send(kicked, spawn);
    }

    @Test
    @DisplayName("clearing a camp sends everyone inside to spawn and waits until they are out of it")
    void clearingWaitsForEveryone() {
        final Player member = playerIn(camp);
        final Player ally = playerIn(camp);
        when(camp.getPlayers()).thenReturn(List.of(member, ally));

        final CompletableFuture<Void> cleared = departures.clear(campInstance);
        verify(placement).send(member, spawn);
        verify(placement).send(ally, spawn);
        assertFalse(cleared.isDone(), "both were accepted by the proxy, and neither has gone yet");

        departures.onChangedWorld(new PlayerChangedWorldEvent(member, camp));
        assertFalse(cleared.isDone());

        departures.onQuit(new PlayerQuitEvent(ally, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        assertTrue(cleared.isDone());
    }

    @Test
    @DisplayName("a player who cannot be sent does not keep a camp from closing")
    void aFailedSendStillClears() {
        final Player member = playerIn(camp);
        when(camp.getPlayers()).thenReturn(List.of(member));
        doReturn(CompletableFuture.failedFuture(new IllegalStateException("no spawn server")))
                .when(placement).locate(eq(MAIN_SPAWN), any());

        final CompletableFuture<Void> cleared = departures.clear(campInstance);

        assertTrue(cleared.isDone());
        assertFalse(cleared.isCompletedExceptionally());
    }
}
