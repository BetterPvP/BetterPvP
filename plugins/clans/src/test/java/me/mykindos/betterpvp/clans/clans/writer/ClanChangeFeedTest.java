package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.events.ClanMemberRemovedElsewhereEvent;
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
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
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
    private final ClanMemberStore members = mock(ClanMemberStore.class);
    private final Clans clans = mock(Clans.class);
    private final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
    private MockedStatic<Bukkit> bukkit;
    private Object previousServer;
    private ClanChangeFeed feed;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        when(clanManager.getObjects()).thenReturn(held);
        when(clanManager.getClanById(any())).thenAnswer(ask -> Optional.ofNullable(held.get(ask.<Long>getArgument(0))));
        for (long id : List.of(1L, 2L, 3L)) {
            hold(id);
        }
        when(repository.getNames(anyCollection())).thenAnswer(ask -> {
            final Map<Long, String> names = new HashMap<>();
            ask.<Collection<Long>>getArgument(0).forEach(id -> names.put(id, "Clan" + id));
            return names;
        });
        feed = new ClanChangeFeed(clans, clanManager, repository, members,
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
        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.contains(1L)));

        // Change 6, for clan 2, never arrived
        deliver(7, 3L);

        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.contains(2L)));
        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.contains(3L)));
    }

    @Test
    @DisplayName("Changes in order re-read only the clans they name")
    void changesInOrderRereadOnlyTheirClans() {
        deliver(5, 1L);
        deliver(6, 3L);

        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.contains(3L)));
        verify(repository, after(300).never()).getNames(argThat(ids -> ids.contains(2L)));
    }

    @Test
    @DisplayName("A change made while the clans loaded shows as missed with the first announcement after it")
    void aChangeDuringTheFirstReadIsCaught() {
        feed.startFrom(4);

        deliver(6, 1L);

        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.contains(2L)));
    }

    @Test
    @DisplayName("A stored change number that stays ahead of what was heard re-reads every clan, once")
    void aStoredNumberAheadOfWhatWasHeardRereadsEveryClan() {
        when(repository.getIds()).thenReturn(List.of(1L, 2L, 3L, 4L));
        feed.startFrom(5);
        when(repository.getChangeSequence()).thenReturn(6L);

        feed.checkForMissedChanges();
        verify(repository, after(300).never()).getNames(argThat(ids -> ids.contains(2L)));

        // Still ahead a check later, so its announcement was lost rather than slow
        feed.checkForMissedChanges();
        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.contains(2L)));
        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.contains(4L)));

        feed.checkForMissedChanges();
        verify(repository, after(300).times(1)).getNames(argThat(ids -> ids.contains(2L)));
    }

    @Test
    @DisplayName("A missed change reads each part once for every clan, and leaves vaults and mailboxes to their opening")
    void aMissedChangeReadsEachPartOnceForEveryClan() {
        deliver(5, 1L);
        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.equals(List.of(1L))));

        deliver(7, 3L);

        verify(repository, timeout(2_000)).getNames(argThat(ids -> ids.containsAll(List.of(1L, 2L, 3L))));
        verify(repository, timeout(2_000)).getProperties(argThat((Collection<Long> ids) -> ids.size() == 3));
        verify(repository, timeout(2_000)).getHomes(argThat(ids -> ids.size() == 3));
        verify(repository, after(300).never()).getMetadata(anyLong());
    }

    @Test
    @DisplayName("A drain's announcement sets the energy it left, without reading the clans")
    void aDrainAnnouncementSetsTheEnergyLeft() {
        feed.onChange(BusMessage.of("clans.changed", new ClanChange(5, ClanOp.ENERGY_DRAIN, List.of(1L, 9L),
                ClanDrains.encode(Map.of(1L, 640, 9L, 12))).toPayload()));

        verify(held.get(1L), timeout(2_000)).putProperty(ClanProperty.ENERGY.name(), 640, true);
        verify(repository, after(300).never()).getNames(anyCollection());
    }

    @Test
    @DisplayName("Reading many clans again applies them a few per tick, oldest read first")
    void manyClansAreAppliedAFewPerTick() throws ReflectiveOperationException {
        final List<Runnable> ticks = new ArrayList<>();
        final BukkitScheduler scheduler = scheduleInto(ticks);
        final List<Long> ids = LongStream.rangeClosed(1, 60).boxed().toList();
        ids.forEach(this::hold);

        try {
            feed.refresh(ids, EnumSet.of(ClanChangeFeed.Part.CLAN));
            verify(scheduler, timeout(2_000)).runTask(any(Plugin.class), any(Runnable.class));
            ticks.removeFirst().run();

            verify(held.get(25L)).setName("Clan25");
            verify(held.get(26L), never()).setName(any());

            // A drain heard while older reads wait sets its energy after them, so they cannot put the old one back
            feed.onChange(BusMessage.of("clans.changed", new ClanChange(1, ClanOp.ENERGY_DRAIN, List.of(60L),
                    ClanDrains.encode(Map.of(60L, 640))).toPayload()));
            verify(scheduler, timeout(2_000).times(2)).runTask(any(Plugin.class), any(Runnable.class));
            while (!ticks.isEmpty()) {
                ticks.removeFirst().run();
            }
            final InOrder order = inOrder(held.get(60L));
            order.verify(held.get(60L)).setName("Clan60");
            order.verify(held.get(60L)).putProperty(ClanProperty.ENERGY.name(), 640, true);
        } finally {
            releaseScheduler();
        }
    }

    @Test
    @DisplayName("A read taken before a disband is applied before it, however many reads wait their tick")
    void aReadBeforeADisbandNeverBringsTheClanBack() throws ReflectiveOperationException {
        final List<Runnable> ticks = new ArrayList<>();
        final BukkitScheduler scheduler = scheduleInto(ticks);
        final List<Long> ids = LongStream.rangeClosed(1, 60).boxed().toList();
        ids.forEach(this::hold);
        final Clan disbanded = held.get(60L);

        try {
            feed.refresh(ids, EnumSet.of(ClanChangeFeed.Part.CLAN));
            verify(scheduler, timeout(2_000)).runTask(any(Plugin.class), any(Runnable.class));
            ticks.removeFirst().run();

            // Clan 60 is disbanded while its earlier read still waits for its tick
            when(repository.getNames(anyCollection())).thenReturn(Map.of());
            feed.onChange(BusMessage.of("clans.changed",
                    new ClanChange(1, ClanOp.DISBAND, List.of(60L)).toPayload()));
            verify(scheduler, timeout(2_000).times(2)).runTask(any(Plugin.class), any(Runnable.class));
            while (!ticks.isEmpty()) {
                ticks.removeFirst().run();
            }

            verify(disbanded).setName("Clan60");
            assertFalse(held.containsKey(60L));
        } finally {
            releaseScheduler();
        }
    }

    @Test
    @DisplayName("A clan disbanded elsewhere is let go even when the clans read with it fail to read")
    void aDisbandIsAppliedWhenOtherClansFailToRead() throws ReflectiveOperationException {
        final List<Runnable> ticks = new ArrayList<>();
        final BukkitScheduler scheduler = scheduleInto(ticks);
        when(repository.getNames(anyCollection())).thenReturn(Map.of(2L, "Clan2"));
        when(members.getMembers(anyCollection())).thenThrow(new IllegalStateException("relation does not exist"));

        try {
            feed.refresh(List.of(1L, 2L), EnumSet.of(ClanChangeFeed.Part.CLAN));
            verify(scheduler, timeout(2_000)).runTask(any(Plugin.class), any(Runnable.class));
            ticks.removeFirst().run();

            assertFalse(held.containsKey(1L));
            assertTrue(held.containsKey(2L));
        } finally {
            releaseScheduler();
        }
    }

    @Test
    @DisplayName("A member dropped on another server is announced here once they are off the clan, if they are online")
    void aMemberRemovedElsewhereIsAnnounced() throws ReflectiveOperationException {
        final List<Runnable> ticks = new ArrayList<>();
        final BukkitScheduler scheduler = scheduleInto(ticks);
        final Clan clan = held.get(1L);
        final Player kicked = mock(Player.class);
        final ClanMember member = mock(ClanMember.class);
        final UUID id = UUID.randomUUID();
        when(member.getUuid()).thenReturn(id);
        clan.getMembers().add(member);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(kicked);
        when(clanManager.getClanByPlayer(kicked)).thenReturn(Optional.of(clan));
        final PluginManager plugins = Bukkit.getPluginManager();
        final List<Boolean> announcedWhileMember = new ArrayList<>();
        doAnswer(call -> {
            if (call.getArgument(0) instanceof ClanMemberRemovedElsewhereEvent event && event.getPlayer() == kicked) {
                announcedWhileMember.add(clan.getMembers().contains(member));
            }
            return null;
        }).when(plugins).callEvent(any());

        try {
            feed.refresh(List.of(1L), EnumSet.of(ClanChangeFeed.Part.CLAN));
            verify(scheduler, timeout(2_000)).runTask(any(Plugin.class), any(Runnable.class));
            ticks.removeFirst().run();

            assertEquals(List.of(false), announcedWhileMember);
            verify(kicked).removeMetadata("clan", clans);
        } finally {
            releaseScheduler();
        }
    }

    /** Runs the feed's main-thread work only when the test runs what lands in {@code ticks}. */
    private BukkitScheduler scheduleInto(List<Runnable> ticks) throws ReflectiveOperationException {
        final BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTask(any(Plugin.class), any(Runnable.class))).thenAnswer(ask -> {
            ticks.add(ask.getArgument(1));
            return null;
        });
        when(scheduler.runTaskLater(any(Plugin.class), any(Runnable.class), anyLong())).thenAnswer(ask -> {
            ticks.add(ask.getArgument(1));
            return null;
        });
        // The feed reads on its own thread, which the static mock does not reach
        final Server server = mock(Server.class);
        final PluginManager plugins = mock(PluginManager.class);
        when(server.getScheduler()).thenReturn(scheduler);
        when(server.getPluginManager()).thenReturn(plugins);
        final Field serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        serverField.set(null, server);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
        when(clans.isEnabled()).thenReturn(true);
        return scheduler;
    }

    private void releaseScheduler() throws ReflectiveOperationException {
        final Field serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        serverField.set(null, previousServer);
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
