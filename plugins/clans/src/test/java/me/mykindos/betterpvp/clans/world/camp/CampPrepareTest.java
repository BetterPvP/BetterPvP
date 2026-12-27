package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.writer.CampGrant;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.storage.SiteRecord;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Preparing a camp to open")
class CampPrepareTest {

    private static final long CLAN = 7;
    private static final SiteKey KEY = Camps.keyFor(CLAN);

    private final CompletableFuture<Optional<SiteRecord>> record = new CompletableFuture<>();
    private final CompletableFuture<List<CampGrant>> grants = new CompletableFuture<>();
    private final SiteStorage storage = mock(SiteStorage.class);
    private final ClanWriter writer = mock(ClanWriter.class);
    private CampStore store;
    private Camps camps;

    @BeforeEach
    void setUp() {
        when(storage.read(KEY)).thenReturn(record);
        when(writer.campGrants(CLAN)).thenReturn(grants);
        store = CampFixtures.hostingCampStore(storage, CLAN);
        final CampPermissions permissions = new CampPermissions(mock(ClanManager.class), store,
                mock(CampConfig.class), writer);
        camps = new Camps(mock(ClanManager.class), store, mock(SiteInstances.class), new SiteOwners(),
                CampsTest.defaultServerConfig(), permissions, mock(CampDepartures.class));
    }

    @Test
    @DisplayName("the record and the stored permissions are both asked for before either answers")
    void readsBothAtOnce() {
        final CompletableFuture<Void> prepared = camps.prepare(KEY);

        verify(storage).read(KEY);
        verify(writer).campGrants(CLAN);
        assertFalse(prepared.isDone());

        grants.complete(List.of(new CampGrant(CampGrant.Scope.ALLY_CONTAINERS, null, null, true)));
        assertFalse(prepared.isDone(), "the permissions wait for the record they apply to");
        record.complete(Optional.empty());

        prepared.join();
        assertEquals(Boolean.TRUE, store.cached(CLAN).orElseThrow().getAllyContainers(),
                "permissions read before the record are applied once it is held");
    }

    @Test
    @DisplayName("items saved in a lockbox move into their Storehouse's storage, beside what its chests hold")
    void lockboxItemsMoveIntoTheStorehouse() {
        final UUID storehouse = UUID.randomUUID();
        final UUID gone = UUID.randomUUID();
        final CompletableFuture<Void> prepared = camps.prepare(KEY);
        grants.complete(List.of());
        record.complete(Optional.of(new SiteRecord("""
                {"holding": {"structures": [{"id": "%1$s", "type": "storehouse", "condition": "ACTIVE",
                   "storage": {"1,0,0": ["ZGlydA=="]}}]},
                 "lockboxes": {"%1$s": ["c3RvbmU=", null], "%2$s": ["aXJvbg=="]}}
                """.formatted(storehouse, gone).getBytes(StandardCharsets.UTF_8), 1)));

        prepared.join();

        final Camp camp = store.cached(CLAN).orElseThrow();
        assertEquals(Map.of("1,0,0", List.of("ZGlydA=="), "lockbox", Arrays.asList("c3RvbmU=", null)),
                camp.getHolding().find(storehouse).orElseThrow().getStorage());
        assertEquals(Map.of(gone, List.of("aXJvbg==")), camp.getLockboxes(), "one without its Storehouse stays saved");
    }

    @Test
    @DisplayName("a record that cannot be read fails the open")
    void aFailedRecordFailsThePrepare() {
        final CompletableFuture<Void> prepared = camps.prepare(KEY);
        grants.complete(List.of());
        record.completeExceptionally(new IllegalStateException("the database blinked"));

        assertThrows(CompletionException.class, prepared::join);
        assertTrue(store.cached(CLAN).isEmpty(), "no empty camp is held in its place");
    }

    @Test
    @DisplayName("permissions that cannot be read fail the open")
    void failedPermissionsFailThePrepare() {
        final CompletableFuture<Void> prepared = camps.prepare(KEY);
        grants.completeExceptionally(new IllegalStateException("the database blinked"));
        record.complete(Optional.empty());

        assertThrows(CompletionException.class, prepared::join);
    }
}
