package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Site instances and where players live are kept in Postgres")
class DatabaseSiteStoresTest {

    private static Database database;
    private Realm originalRealm;
    private World world;

    @BeforeAll
    static void database() {
        database = TestPostgres.create(null, "site_stores");
        insertClient(4242L);
        insertClient(5151L);
    }

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("camps/7");
        originalRealm = Core.getCurrentRealm();
        realm(1, "camp-1");
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an instance is listed only by the realm and server that saved it, and leaves when deleted")
    void instancesBelongToTheirServer() {
        final DatabaseSiteInstanceStore store = new DatabaseSiteInstanceStore(database);
        final SiteInstance mine = new SiteInstance(UUID.randomUUID(), SiteKey.of("camp", 7L), "camps/7",
                SiteInstance.State.PROVISIONING);
        store.save(mine);
        store.updateState(mine.getId(), SiteInstance.State.READY);

        realm(1, "camp-2");
        final SiteInstance theirs = new SiteInstance(UUID.randomUUID(), SiteKey.of("camp", 8L), "camps/8",
                SiteInstance.State.READY);
        store.save(theirs);
        assertEquals(List.of(theirs.getId()), store.loadAll().stream().map(SiteInstanceStore.Record::getId).toList());

        realm(1, "camp-1");
        final SiteInstanceStore.Record record = store.loadAll().getFirst();
        assertEquals(mine.getId(), record.getId());
        assertEquals(SiteKey.of("camp", 7L), record.getKey());
        assertEquals("camps/7", record.getWorld());
        assertEquals(mine.getCreatedAt(), record.getCreatedAt());

        store.delete(mine.getId());
        assertTrue(store.loadAll().isEmpty());
    }

    @Test
    @DisplayName("a player's residence and anchor are saved per kind, replaced on save and gone when cleared")
    void residencesAreSavedPerKind() {
        final DatabaseResidencyStore store = new DatabaseResidencyStore(database);
        final long client = 4242L;
        final Residence home = new Residence(SiteKey.of("camp", 7L), UUID.randomUUID(),
                new ServerLocation("camp-1", new Location(world, 1.5, 64, -2.5, 90, 10)));
        final Residence anchor = new Residence(SiteKey.of("island", 7L), UUID.randomUUID(),
                new ServerLocation("camp-2", new Location(world, 10, 70, 10)));

        store.save(client, ResidencyStore.Kind.RESIDENCE, anchor).join();
        store.save(client, ResidencyStore.Kind.RESIDENCE, home).join();
        store.save(client, ResidencyStore.Kind.ANCHOR, anchor).join();

        final Map<ResidencyStore.Kind, Residence> loaded = store.load(client);
        assertEquals(home.getSite(), loaded.get(ResidencyStore.Kind.RESIDENCE).getSite());
        assertEquals(home.getInstanceId(), loaded.get(ResidencyStore.Kind.RESIDENCE).getInstanceId());
        assertEquals("camp-1", loaded.get(ResidencyStore.Kind.RESIDENCE).getLocation().getServer());
        assertEquals(new Location(world, 1.5, 64, -2.5, 90, 10),
                loaded.get(ResidencyStore.Kind.RESIDENCE).getLocation().getLocation());
        assertEquals("camp-2", loaded.get(ResidencyStore.Kind.ANCHOR).getLocation().getServer());

        store.clear(client, ResidencyStore.Kind.ANCHOR).join();
        assertEquals(List.of(ResidencyStore.Kind.RESIDENCE), List.copyOf(store.load(client).keySet()));
        assertTrue(store.load(999L).isEmpty());
    }

    @Test
    @DisplayName("an unreadable residence row is dropped and the rest still load")
    void anUnreadableRowIsDropped() {
        final DatabaseResidencyStore store = new DatabaseResidencyStore(database);
        final long client = 5151L;
        store.save(client, ResidencyStore.Kind.ANCHOR, new Residence(SiteKey.of("camp", 1L), UUID.randomUUID(),
                new ServerLocation("camp-1", new Location(world, 0, 64, 0)))).join();
        database.getDslContext().execute("insert into site_residency (client, kind, site, owner, instance, server, "
                + "location, updated_at) values (" + client + ", 'RESIDENCE', 'camp', 1, 'not-a-uuid', 'camp-1', "
                + "'camps/7, 0, 64, 0, 0, 0', 0)");

        assertEquals(List.of(ResidencyStore.Kind.ANCHOR), List.copyOf(store.load(client).keySet()));
    }

    private static void insertClient(long client) {
        database.getDslContext().execute("insert into clients (id, uuid, name) values (" + client + ", '"
                + UUID.randomUUID() + "', 'player" + client + "')");
    }

    private static void realm(int id, String server) {
        Core.setCurrentRealm(new Realm(id, new Server(id, server), new Season(id, "test", LocalDate.now())));
    }
}
