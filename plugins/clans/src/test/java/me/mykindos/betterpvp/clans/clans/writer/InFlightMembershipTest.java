package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanInsuranceStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanMemberStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanPillageStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRelationStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.clans.repository.ClanTerritoryStore;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InFlightMembershipTest {

    private final Map<Long, Clan> held = new ConcurrentHashMap<>();
    private final List<ClanMember> members = new ArrayList<>();
    private final ClanMemberStore memberStore = mock(ClanMemberStore.class);
    private final ClanRelationStore relations = mock(ClanRelationStore.class);
    private final ClanRepository repository = mock(ClanRepository.class);
    private final HeldBus bus = new HeldBus();
    private final ClanMember joining = new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.RECRUIT, "Alex");
    private Field serverField;
    private Object previousServer;
    private Clan clan;
    private ClanChangeFeed feed;
    private ServiceClanWriter writer;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // The feed folds reads in on its own thread, which a static mock does not reach
        serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        serverField.set(null, mock(Server.class, RETURNS_DEEP_STUBS));
        final ClanManager clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getObjects()).thenReturn(held);
        when(clanManager.getClanById(any())).thenAnswer(ask -> Optional.ofNullable(held.get(ask.<Long>getArgument(0))));
        clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(1L);
        when(clan.getMembers()).thenReturn(members);
        when(clan.getAlliances()).thenReturn(new ArrayList<>());
        when(clan.getEnemies()).thenReturn(new ArrayList<>());
        when(clan.getMemberByUUID(any(UUID.class))).thenAnswer(ask -> members.stream()
                .filter(member -> member.getUuid().equals(ask.getArgument(0))).findFirst());
        held.put(1L, clan);
        when(repository.getNames(anyCollection())).thenReturn(Map.of(1L, "Wolves"));
        // Postgres does not have the join yet
        when(memberStore.getMembers(anyCollection())).thenReturn(Map.of(1L, List.of()));
        feed = new ClanChangeFeed(mock(Clans.class), clanManager, repository, memberStore, relations,
                mock(ClanTerritoryStore.class), mock(ClanInsuranceStore.class), mock(ClanPillageStore.class),
                () -> mock(CampPermissions.class), () -> mock(ClanBank.class));
        writer = WriterFixtures.serviceClanWriter(mock(Clans.class), bus, feed, repository);
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        serverField.set(null, previousServer);
    }

    @Test
    @DisplayName("A member who just joined here stays a member while another change re-reads the clan")
    void aJoinInFlightSurvivesARereadOfTheClan() throws Exception {
        members.add(joining);
        writer.addMember(clan, joining);

        // Another member's change on another server is announced before the service answers the join
        reread();

        assertTrue(members.contains(joining));
    }

    @Test
    @DisplayName("A join the service refused is undone by the next read")
    void aRefusedJoinIsUndone() throws Exception {
        members.add(joining);
        writer.addMember(clan, joining);
        reread();

        bus.answer(ClanReply.refused("already in another clan"));
        reread();

        assertFalse(members.contains(joining));
    }

    @Test
    @DisplayName("A member who just left here stays gone while another change re-reads the clan")
    void aLeaveInFlightSurvivesARereadOfTheClan() throws Exception {
        when(memberStore.getMembers(anyCollection())).thenReturn(Map.of(1L, List.of(joining)));
        writer.removeMember(clan, joining, null);

        reread();

        assertFalse(members.contains(joining));
    }

    /** Re-reads the clan and waits for the read to be folded in. */
    private void reread() throws InterruptedException {
        clearInvocations(repository, relations);
        feed.refresh(List.of(1L), EnumSet.of(ClanChangeFeed.Part.CLAN));
        verify(relations, timeout(2_000).atLeastOnce()).getEnemyIds(anyCollection());
        Thread.sleep(200);
    }

    /** Holds every request until {@link #answer} is called. */
    private static final class HeldBus implements MessageBus {

        private final List<CompletableFuture<List<BusMessage>>> held = new ArrayList<>();
        private final List<BusMessage> requests = new ArrayList<>();

        void answer(ClanReply reply) {
            for (int i = 0; i < held.size(); i++) {
                held.get(i).complete(List.of(requests.get(i).replyWith(reply.toPayload())));
            }
        }

        @Override
        public void publish(@NotNull BusMessage message) {
        }

        @Override
        public @NotNull CompletableFuture<List<BusMessage>> request(@NotNull BusMessage message,
                                                                    @NotNull Duration timeout) {
            final CompletableFuture<List<BusMessage>> reply = new CompletableFuture<>();
            requests.add(message);
            held.add(reply);
            return reply;
        }

        @Override
        public void subscribe(@NotNull String topic, @NotNull Consumer<BusMessage> handler) {
        }

        @Override
        public void answer(@NotNull String topic, @NotNull Function<BusMessage, Optional<BusMessage>> responder) {
        }

        @Override
        public boolean isAvailable() {
            return true;
        }
    }
}
