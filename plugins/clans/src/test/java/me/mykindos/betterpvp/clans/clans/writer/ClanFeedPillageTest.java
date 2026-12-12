package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.pillage.PillageFixtures;
import me.mykindos.betterpvp.clans.clans.pillage.PillageHandler;
import me.mykindos.betterpvp.clans.clans.pillage.StoredPillage;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.protocol.ClanChange;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class ClanFeedPillageTest {

    private final Map<Long, Clan> held = new ConcurrentHashMap<>();
    private final ClanRepository repository = mock(ClanRepository.class);
    private final ClanPillageStore pillageStore = mock(ClanPillageStore.class);
    private final PillageHandler pillages = PillageFixtures.pillageHandler(mock(Clans.class));
    private MockedStatic<Bukkit> bukkit;
    private ClanChangeFeed feed;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getObjects()).thenReturn(held);
        when(clanManager.getPillageHandler()).thenReturn(pillages);
        when(clanManager.getClanById(any())).thenAnswer(ask -> Optional.ofNullable(held.get(ask.<Long>getArgument(0))));
        for (long id : List.of(1L, 2L)) {
            final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
            when(clan.getId()).thenReturn(id);
            when(clan.getMembers()).thenReturn(new ArrayList<>());
            when(clan.getAlliances()).thenReturn(new ArrayList<>());
            when(clan.getEnemies()).thenReturn(new ArrayList<>());
            when(clan.getTerritory()).thenReturn(new ArrayList<>());
            held.put(id, clan);
        }
        when(repository.getNames(anyCollection())).thenReturn(Map.of(1L, "Clan1", 2L, "Clan2"));
        when(pillageStore.getActivePillages()).thenReturn(List.of(new StoredPillage(1L, 2L, 1L, Long.MAX_VALUE)));
        feed = new ClanChangeFeed(mock(Clans.class), clanManager, repository, mock(ClanMemberStore.class),
                mock(ClanRelationStore.class), mock(ClanTerritoryStore.class), mock(ClanInsuranceStore.class),
                pillageStore, () -> mock(CampPermissions.class), () -> mock(ClanBank.class));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("A pillage started elsewhere is tracked here once its change arrives")
    void aPillageStartedElsewhereIsTrackedHere() {
        feed.onChange(BusMessage.of("clans.changed", new ClanChange(1, ClanOp.PILLAGE, List.of(1L, 2L)).toPayload()));

        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            while (!pillages.isBeingPillaged(held.get(2L))) {
                Thread.onSpinWait();
            }
        });
        assertTrue(pillages.isPillaging(held.get(1L), held.get(2L)));
    }
}
