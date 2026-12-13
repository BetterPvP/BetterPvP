package me.mykindos.betterpvp.core.world.zone.discovery;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.AsyncClientLoadEvent;
import me.mykindos.betterpvp.core.client.events.ClientUnloadEvent;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.world.zone.PlayerEnterZoneEvent;
import me.mykindos.betterpvp.core.world.zone.Zone;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Discovery follows players: entering a zone may discover it, loading a client warms its discoveries, and unloading
 * one forgets them. When the database can't answer, each read comes back empty and each write is dropped rather
 * than failing whoever asked.
 */
@DisplayName("Zone discovery wiring")
class ZoneDiscoveryWiringTest {

    @Test
    @DisplayName("entering a zone, loading and unloading a client each reach the discovery service")
    void listenerForwards() {
        final ZoneDiscoveryService service = mock(ZoneDiscoveryService.class);
        final ZoneDiscoveryListener listener = new ZoneDiscoveryListener(service);
        final Player player = mock(Player.class);
        final Zone zone = mock(Zone.class);
        final Client client = mock(Client.class);
        final UUID uuid = UUID.randomUUID();
        when(client.getUniqueId()).thenReturn(uuid);

        final PlayerEnterZoneEvent enter = mock(PlayerEnterZoneEvent.class);
        when(enter.getPlayer()).thenReturn(player);
        when(enter.getZone()).thenReturn(zone);
        listener.onEnterZone(enter);
        verify(service).discover(player, zone);

        final AsyncClientLoadEvent load = mock(AsyncClientLoadEvent.class);
        when(load.getClient()).thenReturn(client);
        listener.onClientLoad(load);
        verify(service).loadForClient(client);

        final ClientUnloadEvent unload = mock(ClientUnloadEvent.class);
        when(unload.getClient()).thenReturn(client);
        listener.onClientUnload(unload);
        verify(service).clear(uuid);
    }

    @Test
    @DisplayName("with its tables gone, reads come back empty and writes are dropped")
    void databaseFailures() {
        final Database database = TestPostgres.create(null, "zone_discovery_broken");
        database.getDslContext().execute("drop table zone_discoveries");
        database.getDslContext().execute("drop table zones");
        final ZoneDiscoveryRepository repository = new ZoneDiscoveryRepository(database);

        assertNull(repository.ensureZoneId("harbour", "Harbour").join());
        assertNull(repository.insertDiscovery(1, 2).join());
        assertEquals(Map.of(), repository.loadForClient(1).join());
        assertEquals(List.of(), repository.listForClient(1).join());
        assertNull(repository.deleteForClientAndKey(1, "harbour").join());
        assertNull(repository.deleteAllForClient(1).join());
    }
}
