package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.writer.CampGrant;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.storage.SiteRecord;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import me.mykindos.betterpvp.core.world.site.storage.StaleSiteRecordException;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Writing camp records at the version they were read at")
class CampStoreTest {

    private static final long CLAN = 7;

    @Test
    @DisplayName("writes one after another each carry the version the last one left")
    void writesFollowEachOther() {
        final Versioned storage = new Versioned();
        final CampStore store = CampFixtures.campStore(storage);
        store.load(CLAN).join().setSkin("shore");

        store.save(CLAN);
        store.save(CLAN);
        store.save(CLAN).join();

        assertEquals(3, storage.records.get(Camps.keyFor(CLAN)).getVersion());
    }

    @Test
    @DisplayName("a camp another server wrote since it was read is not overwritten")
    void aStaleCampIsNotOverwritten() {
        final Versioned storage = new Versioned();
        final CampStore here = CampFixtures.campStore(storage);
        here.load(CLAN).join().setSkin("here");

        final CampStore elsewhere = CampFixtures.campStore(storage);
        elsewhere.load(CLAN).join().setSkin("elsewhere");
        elsewhere.save(CLAN).join();

        assertThrows(CompletionException.class, () -> here.save(CLAN).join(), "a refused write is not a saved camp");

        assertEquals("elsewhere", CampFixtures.campStore(storage).load(CLAN).join().getSkin());
    }

    @Test
    @DisplayName("a camp refused as stale is read again, so the next write lands on top of the newer one")
    void aStaleCampIsReadAgain() {
        final Versioned storage = new Versioned();
        final CampStore here = CampFixtures.campStore(storage);
        here.load(CLAN).join().setSkin("here");
        final CampStore elsewhere = CampFixtures.campStore(storage);
        elsewhere.load(CLAN).join().setSkin("elsewhere");
        elsewhere.save(CLAN).join();

        assertThrows(CompletionException.class, () -> here.save(CLAN).join());
        here.cached(CLAN).orElseThrow().setSkin(here.cached(CLAN).orElseThrow().getSkin() + " and here");
        here.save(CLAN).join();

        assertEquals("elsewhere and here", CampFixtures.campStore(storage).load(CLAN).join().getSkin());
    }

    @Test
    @DisplayName("loading a camp again picks up what another server wrote since it was first read")
    void loadingAgainReadsTheCurrentRecord() {
        final Versioned storage = new Versioned();
        final CampStore watching = CampFixtures.campStore(storage);
        watching.load(CLAN).join();

        final CampStore hosting = CampFixtures.campStore(storage);
        hosting.load(CLAN).join().setSkin("built since");
        hosting.save(CLAN).join();

        assertEquals("built since", watching.load(CLAN).join().getSkin());
        assertEquals("built since", watching.cached(CLAN).orElseThrow().getSkin());
    }

    @Test
    @DisplayName("loading a camp nobody wrote since it was read checks its version and does not read it whole again")
    void loadingAnUnchangedCampOnlyChecksItsVersion() {
        final Versioned storage = new Versioned();
        final CampStore hosting = CampFixtures.campStore(storage);
        hosting.load(CLAN).join().setSkin("built");
        hosting.save(CLAN).join();

        final CampStore here = CampFixtures.campStore(storage);
        final Camp camp = here.load(CLAN).join();
        final int reads = storage.reads;

        assertSame(camp, here.load(CLAN).join());
        assertEquals(reads, storage.reads, "the held copy is as new as the stored one");

        hosting.cached(CLAN).orElseThrow().setSkin("rebuilt");
        hosting.save(CLAN).join();

        assertEquals("rebuilt", here.load(CLAN).join().getSkin());
        assertEquals(reads + 1, storage.reads, "a newer record is read once");
    }

    @Test
    @DisplayName("loading a camp this server changed and has not written keeps the change")
    void loadingAgainKeepsUnwrittenChanges() {
        final Versioned storage = new Versioned();
        final CampStore here = CampFixtures.campStore(storage);
        final Camp camp = here.load(CLAN).join();
        camp.setSkin("changed here");
        here.changed(CLAN);

        assertSame(camp, here.load(CLAN).join());
    }

    @Test
    @DisplayName("a camp that could not be read is read again next time, not held empty")
    void aFailedReadIsTriedAgain() {
        final Versioned storage = new Versioned();
        final CampStore hosting = CampFixtures.campStore(storage);
        hosting.load(CLAN).join().setSkin("built");
        hosting.save(CLAN).join();

        final CampStore here = CampFixtures.campStore(storage);
        storage.failNextRead = true;
        assertThrows(CompletionException.class, () -> here.load(CLAN).join(), "a camp world must not open empty");
        assertTrue(here.cached(CLAN).isEmpty());

        assertEquals("built", here.load(CLAN).join().getSkin());
    }

    @Test
    @DisplayName("a camp world does not open when its record could not be read")
    void aFailedReadFailsPrepare() {
        final Versioned storage = new Versioned();
        final CampStore store = CampFixtures.campStore(storage);
        final Camps camps = new Camps(mock(ClanManager.class), store, mock(SiteInstances.class), new SiteOwners(),
                CampsTest.defaultServerConfig(), mock(CampPermissions.class), mock(CampDepartures.class));
        storage.failNextRead = true;

        assertThrows(CompletionException.class, () -> camps.prepare(Camps.keyFor(CLAN)).join());
    }

    @Test
    @DisplayName("a server that does not host the camp changes its copy of a permission but never writes the record")
    void aGrantOnANonHostIsNotWritten() {
        final Versioned storage = new Versioned();
        final CampStore elsewhere = CampFixtures.networkedCampStore(storage);
        elsewhere.load(CLAN).join();

        permissions(elsewhere, mock(ClanWriter.class)).apply(CLAN, allyContainers(true));
        elsewhere.flush().join();

        assertEquals(Boolean.TRUE, elsewhere.cached(CLAN).orElseThrow().getAllyContainers(), "its copy still reads right");
        assertFalse(storage.records.containsKey(Camps.keyFor(CLAN)), "only the host writes a camp");
    }

    @Test
    @DisplayName("the server hosting the camp writes a permission into its record")
    void aGrantOnTheHostIsWritten() {
        final Versioned storage = new Versioned();
        final CampStore host = CampFixtures.hostingCampStore(storage, CLAN);
        host.load(CLAN).join();

        permissions(host, mock(ClanWriter.class)).apply(CLAN, allyContainers(true));
        host.flush().join();

        assertEquals(Boolean.TRUE, CampFixtures.campStore(storage).load(CLAN).join().getAllyContainers());
    }

    @Test
    @DisplayName("the host whose write comes back stale keeps its own change and writes it over the record")
    void aStaleWriteOnTheHostKeepsItsChange() {
        final Versioned storage = new Versioned();
        final CampStore host = CampFixtures.hostingCampStore(storage, CLAN);
        host.load(CLAN).join().getResources().merge("wood", 10, Integer::sum);
        host.changed(CLAN);

        final CampStore elsewhere = CampFixtures.campStore(storage);
        elsewhere.load(CLAN).join().setSkin("elsewhere");
        elsewhere.save(CLAN).join();

        host.flush().join();

        assertEquals(10, CampFixtures.campStore(storage).load(CLAN).join().getResource("wood"),
                "the wood deposited on the host is in the stored record");
        assertEquals(10, host.cached(CLAN).orElseThrow().getResource("wood"), "and the host's open camp still has it");
    }

    @Test
    @DisplayName("the server opening a camp applies the permissions stored for it, and writes them into the record")
    void openingACampAppliesTheStoredGrants() {
        final Versioned storage = new Versioned();
        final CampStore host = CampFixtures.hostingCampStore(storage, CLAN);
        final ClanWriter writer = mock(ClanWriter.class);
        when(writer.campGrants(CLAN)).thenReturn(CompletableFuture.completedFuture(List.of(allyContainers(true))));
        final CampPermissions permissions = permissions(host, writer);
        final Camps camps = new Camps(mock(ClanManager.class), host, mock(SiteInstances.class), new SiteOwners(),
                CampsTest.defaultServerConfig(), permissions, mock(CampDepartures.class));

        camps.prepare(Camps.keyFor(CLAN)).join();
        host.flush().join();

        assertEquals(Boolean.TRUE, CampFixtures.campStore(storage).load(CLAN).join().getAllyContainers());
    }

    private static CampPermissions permissions(CampStore store, ClanWriter writer) {
        return new CampPermissions(mock(ClanManager.class), store, mock(CampConfig.class), writer);
    }

    private static CampGrant allyContainers(boolean allowed) {
        return new CampGrant(CampGrant.Scope.ALLY_CONTAINERS, null, null, allowed);
    }

    /** Refuses a write that names a version other than the stored one, as every store must. */
    @Test
    @DisplayName("a deleted camp is gone from storage and from this server, and a new one starts from nothing")
    void aDeletedCampIsGone() {
        final Versioned storage = new Versioned();
        final CampStore store = CampFixtures.campStore(storage);
        store.load(CLAN).join().setSkin("shore");
        store.save(CLAN).join();

        store.delete(CLAN);

        assertFalse(storage.records.containsKey(Camps.keyFor(CLAN)));
        assertTrue(store.cached(CLAN).isEmpty());
        assertNull(store.load(CLAN).join().getSkin(), "A clan that founds a camp again starts a fresh one");
        store.save(CLAN).join();
        assertEquals(1, storage.records.get(Camps.keyFor(CLAN)).getVersion(), "Written as a new record");
    }

    @Test
    @DisplayName("a camp this server let go of is read again from storage the next time")
    void aForgottenCampIsReadAgain() {
        final Versioned storage = new Versioned();
        final CampStore here = CampFixtures.campStore(storage);
        here.load(CLAN).join();
        here.forget(CLAN);
        assertTrue(here.cached(CLAN).isEmpty());

        final CampStore elsewhere = CampFixtures.campStore(storage);
        elsewhere.load(CLAN).join().setSkin("elsewhere");
        elsewhere.save(CLAN).join();

        assertEquals("elsewhere", here.load(CLAN).join().getSkin());
    }

    private static final class Versioned implements SiteStorage {

        private final Map<SiteKey, SiteRecord> records = new HashMap<>();
        private boolean failNextRead;
        private int reads;

        @Override
        public @NotNull CompletableFuture<Optional<SiteRecord>> read(@NotNull SiteKey key) {
            reads++;
            if (failNextRead) {
                failNextRead = false;
                return CompletableFuture.failedFuture(new IllegalStateException("the database blinked"));
            }
            return CompletableFuture.completedFuture(Optional.ofNullable(records.get(key)));
        }

        @Override
        public @NotNull CompletableFuture<Long> version(@NotNull SiteKey key) {
            final SiteRecord stored = records.get(key);
            return CompletableFuture.completedFuture(stored == null ? 0L : stored.getVersion());
        }

        @Override
        public @NotNull CompletableFuture<Long> write(@NotNull SiteKey key, byte @NotNull [] data, long version) {
            final SiteRecord stored = records.get(key);
            if ((stored == null ? 0 : stored.getVersion()) != version) {
                return CompletableFuture.failedFuture(new StaleSiteRecordException(key, version));
            }
            records.put(key, new SiteRecord(data, version + 1));
            return CompletableFuture.completedFuture(version + 1);
        }

        @Override
        public @NotNull CompletableFuture<Void> delete(@NotNull SiteKey key) {
            records.remove(key);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<Boolean> exists(@NotNull SiteKey key) {
            return CompletableFuture.completedFuture(records.containsKey(key));
        }
    }
}
