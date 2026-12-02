package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.agones.CampSlotsChangedEvent;
import me.mykindos.betterpvp.core.framework.agones.ServerDrain;
import me.mykindos.betterpvp.core.framework.net.RemoteInstance;
import me.mykindos.betterpvp.core.framework.net.ServerRoom;
import me.mykindos.betterpvp.core.framework.net.SiteDirectory;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.world.terrain.TerrainMask;
import me.mykindos.betterpvp.core.world.terrain.TerrainType;
import me.mykindos.betterpvp.core.world.zone.ColumnMaskBounds;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The site services")
class SiteServicesTest {

    private final SiteInstances instances = mock(SiteInstances.class);
    private ServerMock server;
    private WorldMock spawn;
    private WorldMock campWorld;
    private PlayerMock player;
    private Realm originalRealm;
    private MockedStatic<JavaPlugin> plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        spawn = server.addSimpleWorld("spawn");
        campWorld = server.addSimpleWorld(SiteWorlds.WORLD_ROOT + "camp_1");
        player = TeleportingPlayer.join(server, "Player");
        player.teleport(new Location(spawn, 0, 64, 0));
        when(instances.byWorld(any())).thenReturn(Optional.empty());
        originalRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(new Realm(4, new Server(4, "camp-2"), new Season(4, "test", LocalDate.now())));
        // The vanish effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("leaving a site world sends the player to their fallback, and anywhere else says there's nothing to leave")
    void leaving() {
        final Residency residency = mock(Residency.class);
        final Location home = new Location(spawn, 30, 70, 30);
        when(residency.fallback(player)).thenReturn(home);
        final SiteExitService exits = new SiteExitService(instances, residency);

        exits.leave(player);
        assertEquals(spawn, player.getWorld());
        assertEquals(0, player.getLocation().getBlockX());
        assertTrue(player.nextMessage().contains("not somewhere you can leave"));

        player.teleport(new Location(campWorld, 0, 64, 0));
        exits.leave(player);
        assertEquals(home.getBlockX(), player.getLocation().getBlockX());
        assertEquals(spawn, player.getWorld());
    }

    @Test
    @DisplayName("the player's current instance is the one for their world")
    void currentInstance() {
        final SiteInstance camp = instance(SiteKey.of("camp", 1L), SiteInstance.State.READY);
        when(instances.byWorld(campWorld.getName())).thenReturn(Optional.of(camp));
        final SiteExitService exits = new SiteExitService(instances, mock(Residency.class));

        assertTrue(exits.currentInstance(player).isEmpty());
        player.teleport(new Location(campWorld, 0, 64, 0));
        assertSame(camp, exits.currentInstance(player).orElseThrow());
    }

    @Test
    @DisplayName("hosted camp slots count owned instances that aren't dormant, and are only reported when they change")
    void hostedSlots() {
        final ServerDrain drain = mock(ServerDrain.class);
        when(instances.all()).thenReturn(List.of(
                instance(SiteKey.of("camp", 1L), SiteInstance.State.READY),
                instance(SiteKey.of("camp", 2L), SiteInstance.State.DORMANT),
                instance(SiteKey.of("spawn"), SiteInstance.State.READY)));
        final HostedSiteSlots slots = new HostedSiteSlots(instances, drain);

        slots.report();
        slots.report();
        when(drain.isDraining()).thenReturn(true);
        slots.report();

        final List<CampSlotsChangedEvent> reports = server.getPluginManager().getFiredEvents()
                .filter(CampSlotsChangedEvent.class::isInstance).map(CampSlotsChangedEvent.class::cast).toList();
        assertEquals(2, reports.size());
        assertEquals(1, reports.get(0).getHosted());
        assertEquals(-1, reports.get(0).getCapacity());
        assertEquals(1, reports.get(1).getCapacity());
    }

    @Test
    @DisplayName("a place is named after its site, or else its world, with the zone it's in")
    void places() {
        final SiteRegistry registry = mock(SiteRegistry.class);
        final Site site = mock(Site.class);
        when(site.getDisplayName()).thenReturn(Component.text("Your Camp"));
        when(registry.get("camp")).thenReturn(Optional.of(site));
        when(instances.byWorld(campWorld.getName()))
                .thenReturn(Optional.of(instance(SiteKey.of("camp", 1L), SiteInstance.State.READY)));
        final ZoneManager zones = mock(ZoneManager.class);
        final Zone market = mock(Zone.class);
        when(market.getDisplayName()).thenReturn(Component.text("Market"));
        final Location stall = new Location(spawn, 5, 64, -7);
        when(zones.getZoneAt(stall)).thenReturn(market);
        final Places places = new Places(instances, registry, zones);

        final Whereabouts inCamp = places.of(new Location(campWorld, 1, 65, 2));
        assertEquals("camp-2", inCamp.getServer());
        assertEquals(Component.text("Your Camp"), inCamp.getPlace());
        assertNull(inCamp.getZone());
        assertEquals(65, inCamp.getY());

        final Whereabouts atStall = places.of(stall);
        assertEquals(Component.text("spawn"), atStall.getPlace());
        assertEquals(Component.text("Market"), atStall.getZone());
        assertEquals(-7, atStall.getZ());
    }

    @Test
    @DisplayName("players are located where they stand, except vanished ones and those not on this server")
    void whereabouts() {
        final Places places = mock(Places.class);
        final Whereabouts here = new Whereabouts("camp-2", Component.text("spawn"), null, 0, 64, 0);
        when(places.of(any())).thenReturn(here);
        final EffectManager effects = mock(EffectManager.class);
        final PlayerMock hidden = server.addPlayer();
        when(effects.hasEffect(hidden, EffectTypes.VANISH)).thenReturn(true);
        final UUID elsewhere = UUID.randomUUID();

        final Map<UUID, Whereabouts> found = new LocalPlayerWhereabouts(places, effects)
                .locate(List.of(player.getUniqueId(), hidden.getUniqueId(), elsewhere)).join();

        assertEquals(Map.of(player.getUniqueId(), here), found);
    }

    @Test
    @DisplayName("every instance held here is advertised with the server's room")
    void advertises() {
        final SiteInstance camp = instance(SiteKey.of("camp", 7L), SiteInstance.State.READY);
        camp.addOccupant(player.getUniqueId());
        final SiteInstance loading = instance(SiteKey.of("dungeon", 0L), SiteInstance.State.DORMANT);
        when(instances.all()).thenReturn(List.of(camp, loading));
        final SiteDirectory directory = mock(SiteDirectory.class);

        new SiteAdvertiser(instances, directory).advertise();

        @SuppressWarnings("unchecked")
        final ArgumentCaptor<Collection<RemoteInstance>> held = ArgumentCaptor.forClass(Collection.class);
        final ArgumentCaptor<ServerRoom> room = ArgumentCaptor.forClass(ServerRoom.class);
        verify(directory).publish(held.capture(), room.capture());
        final List<RemoteInstance> advertised = new ArrayList<>(held.getValue());
        assertEquals(2, advertised.size());
        final RemoteInstance first = advertised.getFirst();
        assertEquals(camp.getId(), first.getId());
        assertEquals("camp", first.getSiteId());
        assertEquals(7L, first.getOwnerId());
        assertEquals("camp-2", first.getServer());
        assertTrue(first.isReady());
        assertEquals(1, first.getOccupants());
        assertFalse(advertised.get(1).isReady());
        assertEquals("camp-2", room.getValue().getServer());
        assertEquals(1, room.getValue().getOnline());
    }

    @Test
    @DisplayName("column mask bounds cover the columns of one terrain type, at any height, in the mask's world only")
    void columnMaskBounds() {
        final TerrainMask mask = new TerrainMask(spawn);
        mask.set(3, 4, TerrainType.BEACH);
        mask.set(40, 4, TerrainType.BEACH);
        mask.set(5, 5, TerrainType.OCEAN);
        final ColumnMaskBounds beach = new ColumnMaskBounds(mask, TerrainType.BEACH);

        assertTrue(beach.contains(new Location(spawn, 3, 200, 4)));
        assertFalse(beach.contains(new Location(spawn, 5, 64, 5)));
        assertFalse(beach.contains(new Location(campWorld, 3, 64, 4)));
        assertTrue(beach.containsColumn(spawn, 40, 0, 4));
        assertFalse(beach.containsColumn(campWorld, 40, 0, 4));
        assertSame(spawn, beach.getWorld());
        assertEquals(Set.of(Chunk.getChunkKey(0, 0), Chunk.getChunkKey(2, 0)), beach.coveredChunks());
    }

    private SiteInstance instance(SiteKey key, SiteInstance.State state) {
        return new SiteInstance(UUID.randomUUID(), key, campWorld.getName(), state);
    }
}
