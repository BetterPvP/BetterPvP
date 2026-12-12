package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampFixtures;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CampWageFundTest {

    private static final long CLAN = 42;
    private static final SiteKey SITE = Camps.keyFor(CLAN);

    private final CampStore store = mock(CampStore.class);
    private final CampWageFund fund = new CampWageFund(store);

    @Test
    void ac41_theFundIsABalanceOnTheCampRecord() {
        final Camp camp = new Camp();
        when(store.cached(CLAN)).thenReturn(Optional.of(camp));
        assertEquals(0, fund.balance(SITE));

        fund.deposit(SITE, 500);
        assertEquals(500, camp.getWageFund());
        assertEquals(500, fund.balance(SITE));

        fund.withdraw(SITE, 300);
        assertEquals(200, fund.balance(SITE));
        fund.withdraw(SITE, 1_000);
        assertEquals(0, fund.balance(SITE), "never below 0");
        verify(store, times(3)).changed(CLAN);
    }

    @Test
    void aServerNotHostingTheCampNeverWritesItsFund() {
        final SiteStorage storage = mock(SiteStorage.class);
        when(storage.read(SITE)).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(storage.write(any(SiteKey.class), any(byte[].class), anyLong()))
                .thenReturn(CompletableFuture.completedFuture(1L));
        final CampStore elsewhere = CampFixtures.networkedCampStore(storage);
        elsewhere.load(CLAN).join();

        new CampWageFund(elsewhere).deposit(SITE, 500);
        elsewhere.flush().join();

        assertEquals(500, elsewhere.cached(CLAN).orElseThrow().getWageFund(), "its copy still reads right");
        verify(storage, never()).write(any(SiteKey.class), any(byte[].class), anyLong());
    }

    @Test
    void ac41_withNoCampLoadedNothingChanges() {
        when(store.cached(CLAN)).thenReturn(Optional.empty());
        assertEquals(0, fund.balance(SITE));
        fund.deposit(SITE, 500);
        fund.withdraw(SITE, 100);
        verify(store, never()).changed(anyLong());
    }
}
