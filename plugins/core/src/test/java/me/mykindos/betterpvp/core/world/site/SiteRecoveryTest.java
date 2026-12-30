package me.mykindos.betterpvp.core.world.site;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * On boot, instances of cloned worlds are thrown away, instances of adopted or owned worlds come back dormant, and
 * cloned folders no record claims are swept.
 */
@DisplayName("Site recovery")
class SiteRecoveryTest {

    private final SiteInstanceStore store = mock(SiteInstanceStore.class);
    private final SiteRegistry registry = mock(SiteRegistry.class);
    private final SiteWorlds worlds = mock(SiteWorlds.class);
    private final SiteRecovery recovery = new SiteRecovery(store, registry, worlds);

    @BeforeEach
    void setUp() {
        site("camp", WorldSource.own("camps"));
        site("dungeon", WorldSource.clone("dungeon_template"));
        when(registry.get("gone")).thenReturn(Optional.empty());
        when(worlds.destroy(anyString())).thenReturn(CompletableFuture.completedFuture(null));
        when(worlds.discard(anyString())).thenReturn(CompletableFuture.completedFuture(null));
        when(worlds.clonedWorldsOnDisk()).thenReturn(CompletableFuture.completedFuture(List.of()));
    }

    @Test
    @DisplayName("an owned site's instance comes back dormant, and its world is kept")
    void ownedSurvives() {
        final SiteInstanceStore.Record camp = record("camp", "camp_world");
        when(store.loadAll()).thenReturn(List.of(camp));

        final List<SiteInstance> survivors = recovery.recover().join();

        assertEquals(1, survivors.size());
        final SiteInstance survivor = survivors.getFirst();
        assertEquals(camp.getId(), survivor.getId());
        assertEquals(camp.getKey(), survivor.getKey());
        assertEquals(SiteInstance.State.DORMANT, survivor.getState());
        verify(store).updateState(camp.getId(), SiteInstance.State.DORMANT);
        verify(worlds, never()).destroy(anyString());
    }

    @Test
    @DisplayName("a cloned site's instance is destroyed with its world and its record")
    void clonesAreDiscarded() {
        final SiteInstanceStore.Record dungeon = record("dungeon", "dungeon_1");
        when(store.loadAll()).thenReturn(List.of(dungeon));

        assertTrue(recovery.recover().join().isEmpty());
        verify(worlds).destroy("dungeon_1");
        verify(store).delete(dungeon.getId());
    }

    @Test
    @DisplayName("an instance of a site that no longer exists is forgotten, and its world is only deleted if it was a clone")
    void unknownSites() {
        final SiteInstanceStore.Record map = record("gone", "gone_world");
        final SiteInstanceStore.Record clone = record("gone", "sites/gone/1");
        when(store.loadAll()).thenReturn(List.of(map, clone));
        when(worlds.clonedWorldsOnDisk()).thenReturn(CompletableFuture.completedFuture(List.of("sites/gone/1")));

        assertTrue(recovery.recover().join().isEmpty());
        verify(store).delete(map.getId());
        verify(store).delete(clone.getId());
        verify(worlds).discard("sites/gone/1");
        verify(worlds, never()).destroy(anyString());
        verify(worlds, never()).discard("gone_world");
    }

    @Test
    @DisplayName("the record goes even when its world can't be destroyed")
    void failedDestroy() {
        final SiteInstanceStore.Record dungeon = record("dungeon", "dungeon_1");
        when(store.loadAll()).thenReturn(List.of(dungeon));
        when(worlds.destroy("dungeon_1")).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("busy")));

        assertTrue(recovery.recover().join().isEmpty());
        verify(store).delete(dungeon.getId());
    }

    @Test
    @DisplayName("cloned folders no record claims are swept, and a failed sweep doesn't stop recovery")
    void sweepsOrphans() {
        when(store.loadAll()).thenReturn(List.of(record("camp", "camp_world"), record("dungeon", "dungeon_1")));
        when(worlds.clonedWorldsOnDisk()).thenReturn(CompletableFuture.completedFuture(
                List.of("camp_world", "dungeon_1", "dungeon_2", "dungeon_3")));
        when(worlds.discard("dungeon_3")).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("locked")));

        assertEquals(1, recovery.recover().join().size());
        verify(worlds).discard("dungeon_2");
        verify(worlds).discard("dungeon_3");
        verify(worlds, never()).discard("camp_world");
        verify(worlds, never()).discard("dungeon_1");
    }

    private void site(String id, WorldSource source) {
        final Site site = mock(Site.class);
        when(site.getWorldSource()).thenReturn(source);
        when(registry.get(id)).thenReturn(Optional.of(site));
    }

    private static SiteInstanceStore.Record record(String siteId, String world) {
        return new SiteInstanceStore.Record(UUID.randomUUID(), SiteKey.of(siteId, 7L), world, 0L);
    }
}
