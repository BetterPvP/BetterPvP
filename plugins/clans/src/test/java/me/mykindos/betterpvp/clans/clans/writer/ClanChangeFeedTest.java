package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.protocol.ClanChange;
import me.mykindos.betterpvp.clans.protocol.ClanDrains;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanChangeFeedTest {

    private final Map<Long, Clan> held = new ConcurrentHashMap<>();
    private final ClanRepository repository = mock(ClanRepository.class);
    private MockedStatic<Bukkit> bukkit;
    private ClanChangeFeed feed;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getObjects()).thenReturn(held);
        when(clanManager.getClanById(any())).thenAnswer(ask -> Optional.ofNullable(held.get(ask.<Long>getArgument(0))));
        for (long id : List.of(1L, 2L, 3L)) {
            hold(id);
            when(repository.getName(id)).thenReturn(Optional.of("Clan" + id));
        }
        feed = new ClanChangeFeed(mock(Clans.class), clanManager, repository, mock(ClanMemberStore.class),
                mock(ClanRelationStore.class), mock(ClanTerritoryStore.class), mock(ClanInsuranceStore.class),
                mock(ClanPillageStore.class), () -> mock(CampPermissions.class), () -> mock(ClanBank.class));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("A change that skips a sequence number re-reads every clan this server holds")
    void aGapRereadsEveryClan() {
        deliver(5, 1L);
        verify(repository, timeout(2_000)).getName(1L);

        // Change 6, for clan 2, never arrived
        deliver(7, 3L);

        verify(repository, timeout(2_000)).getName(2L);
        verify(repository, timeout(2_000)).getName(3L);
    }

    @Test
    @DisplayName("Changes in order re-read only the clans they name")
    void changesInOrderRereadOnlyTheirClans() {
        deliver(5, 1L);
        deliver(6, 3L);

        verify(repository, timeout(2_000)).getName(3L);
        verify(repository, after(300).never()).getName(2L);
    }

    @Test
    @DisplayName("A change made while the clans loaded shows as missed with the first announcement after it")
    void aChangeDuringTheFirstReadIsCaught() {
        feed.startFrom(4);

        deliver(6, 1L);

        verify(repository, timeout(2_000)).getName(2L);
    }

    @Test
    @DisplayName("A stored change number that stays ahead of what was heard re-reads every clan, once")
    void aStoredNumberAheadOfWhatWasHeardRereadsEveryClan() {
        when(repository.getIds()).thenReturn(List.of(1L, 2L, 3L, 4L));
        feed.startFrom(5);
        when(repository.getChangeSequence()).thenReturn(6L);

        feed.checkForMissedChanges();
        verify(repository, after(300).never()).getName(2L);

        // Still ahead a check later, so its announcement was lost rather than slow
        feed.checkForMissedChanges();
        verify(repository, timeout(2_000)).getName(2L);
        verify(repository, timeout(2_000)).getName(4L);

        feed.checkForMissedChanges();
        verify(repository, after(300).times(1)).getName(2L);
    }

    @Test
    @DisplayName("A drain's announcement sets the energy it left, without reading the clans")
    void aDrainAnnouncementSetsTheEnergyLeft() {
        feed.onChange(BusMessage.of("clans.changed", new ClanChange(5, ClanOp.ENERGY_DRAIN, List.of(1L, 9L),
                ClanDrains.encode(Map.of(1L, 640, 9L, 12))).toPayload()));

        verify(held.get(1L), timeout(2_000)).putProperty(ClanProperty.ENERGY.name(), 640, true);
        verify(repository, after(300).never()).getName(anyLong());
    }

    private void deliver(long sequence, long clan) {
        feed.onChange(BusMessage.of("clans.changed", new ClanChange(sequence, ClanOp.RENAME, List.of(clan)).toPayload()));
    }

    private void hold(long id) {
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(id);
        when(clan.getMembers()).thenReturn(new ArrayList<>());
        when(clan.getAlliances()).thenReturn(new ArrayList<>());
        when(clan.getEnemies()).thenReturn(new ArrayList<>());
        when(clan.getTerritory()).thenReturn(new ArrayList<>());
        held.put(id, clan);
    }
}
