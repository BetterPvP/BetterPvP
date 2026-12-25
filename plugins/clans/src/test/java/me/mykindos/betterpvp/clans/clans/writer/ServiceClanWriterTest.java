package me.mykindos.betterpvp.clans.clans.writer;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanProperty;
import me.mykindos.betterpvp.clans.clans.pillage.Pillage;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.clans.repository.ClanRepository;
import me.mykindos.betterpvp.clans.protocol.ClanDrains;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.clans.protocol.ClanMutation;
import me.mykindos.betterpvp.clans.protocol.ClanOp;
import me.mykindos.betterpvp.clans.protocol.ClanRanks;
import me.mykindos.betterpvp.clans.protocol.ClanReply;
import me.mykindos.betterpvp.clans.protocol.ClanTopics;
import me.mykindos.betterpvp.core.components.clans.data.ClanEnemy;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ServiceClanWriterTest {

    private final ServiceBus bus = new ServiceBus();
    private final ClanChangeFeed feed = mock(ClanChangeFeed.class);
    private final ClanEventStore events = mock(ClanEventStore.class);
    private ServiceClanWriter writer;

    @BeforeEach
    void setUp() {
        writer = WriterFixtures.serviceClanWriter(mock(Clans.class), bus, feed, mock(ClanRepository.class), events);
    }

    @Test
    void listensForChangesFromTheStart() {
        assertTrue(bus.subscribed.contains(ClanTopics.CHANGED));
    }

    @Test
    void aPromotionNamesTheRankTheIssuerSawSoTwoAtOnceRaiseTheMemberOnce() {
        // The caller has already raised the member from recruit
        final ClanMember member = new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.MEMBER, "Steve");

        writer.promote(clan(5L), member, null);

        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.MEMBER_PROMOTE, sent.getOp());
        assertEquals(5L, sent.getClan());
        assertEquals(member.getUuid(), sent.getMember());
        assertEquals("RECRUIT", sent.getRank());

        writer.demote(clan(5L), new ClanMember(member.getUuid(), ClanMember.MemberRank.MEMBER, "Steve"), null);
        assertEquals("ADMIN", bus.lastMutation().getRank());
    }

    @Test
    void aLeadershipTransferIsOneChange() {
        final ClanMember leader = new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.ADMIN, "Steve");
        final ClanMember heir = new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.LEADER, "Alex");

        writer.transferLeadership(clan(5L), leader, heir);

        assertEquals(1, bus.requests.size());
        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.LEADER_TRANSFER, sent.getOp());
        assertEquals(heir.getUuid(), sent.getMember());
        assertEquals(leader.getUuid().toString(), sent.getValue());
        assertEquals(leader.getUuid(), sent.getActor());
    }

    @Test
    void anAllianceNamesBothClans() {
        writer.ally(clan(1L), clan(2L), null);

        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.ALLY, sent.getOp());
        assertEquals(2L, sent.getOther());
    }

    @Test
    void anAppliedWriteLeavesTheLocalCopyAlone() {
        bus.answer = ClanReply.applied(1L);

        writer.enemy(clan(1L), clan(2L), null);

        verify(feed, never()).refresh(anyCollection(), anySet());
    }

    @Test
    void aRefusedWriteRereadsTheClansItTouched() {
        bus.answer = ClanReply.refused("not allied");

        writer.setTrust(clan(1L), clan(2L), true, null);

        verify(feed).refresh(List.of(1L, 2L), EnumSet.of(ClanChangeFeed.Part.CLAN));
    }

    @Test
    void anUnansweredWriteRereadsTheClan() {
        bus.answer = null;

        writer.addMember(clan(3L), new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.RECRUIT, "Alex"));

        verify(feed).refresh(List.of(3L), EnumSet.of(ClanChangeFeed.Part.CLAN));
    }

    @Test
    void propertiesAreSentTogetherPerClanAndTheBalanceNever() {
        final Clan clan = clan(4L);
        writer.saveProperty(clan, ClanProperty.ENERGY.name(), 1200);
        writer.saveProperty(clan, ClanProperty.POINTS.name(), 7);
        writer.saveProperty(clan, ClanProperty.ENERGY.name(), 1100);
        writer.saveProperty(clan, ClanProperty.BALANCE.name(), 900);

        writer.flushProperties(true);

        assertEquals(1, bus.requests.size());
        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.PROPERTIES, sent.getOp());
        assertEquals(Map.of("ENERGY", "1100", "POINTS", "7"), sent.getProperties());
    }

    @Test
    void dominanceNamesTheEnemyAndTheValue() {
        writer.setDominance(clan(1L), new ClanEnemy(clan(2L), 35));

        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.DOMINANCE, sent.getOp());
        assertEquals(2L, sent.getOther());
        assertEquals("35", sent.getValue());
    }

    @Test
    void aKillIsSentAsWhatItWasWorthSoKillsOnTwoServersBothCount() {
        final Clan killer = clan(1L);
        final Clan killed = clan(2L);

        writer.killDominance(killer, new ClanEnemy(killed, 46), killed, new ClanEnemy(killer, 0), 6);

        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.DOMINANCE_KILL, sent.getOp());
        assertEquals(1L, sent.getClan());
        assertEquals(2L, sent.getOther());
        assertEquals(6.0, Double.parseDouble(sent.getValue()));
    }

    @Test
    void aVaultSaveCompletesOnlyOnceTheServiceAnswers() {
        final CompletableFuture<List<BusMessage>> answer = new CompletableFuture<>();
        bus.pending = answer;
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(4L);

        final CompletableFuture<Void> saved = writer.saveVault(clan);

        assertFalse(saved.isDone());
        answer.complete(List.of(bus.requests.getLast().replyWith(ClanReply.applied(2L).toPayload())));
        assertTrue(saved.isDone());
    }

    @Test
    void eachWriteNamesItsClanAndWhatItChanges() {
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(1L);
        when(clan.getName()).thenReturn("Wolves");
        when(clan.getCore().getPosition()).thenReturn(null);

        writer.rename(clan, null);
        assertSent(ClanOp.RENAME, 1L, null, "Wolves", null);
        writer.removeAlliance(clan, clan(2L), null);
        assertSent(ClanOp.UNALLY, 1L, 2L, null, null);
        writer.removeEnemy(clan, clan(2L), null);
        assertSent(ClanOp.UNENEMY, 1L, 2L, null, null);
        writer.claim(clan, "world/ 1/ 2", null);
        assertSent(ClanOp.CLAIM, 1L, null, null, "world/ 1/ 2");
        writer.unclaim(clan, "world/ 1/ 2", null);
        assertSent(ClanOp.UNCLAIM, 1L, null, null, "world/ 1/ 2");
        writer.setCore(clan, null);
        assertSent(ClanOp.CORE, 1L, null, null, "");
        writer.saveMailbox(clan).join();
        assertEquals(ClanOp.MAILBOX, bus.lastMutation().getOp());
        writer.disband(clan, null);
        assertSent(ClanOp.DISBAND, 1L, null, null, null);
    }

    @Test
    void aMailboxSaveTheServiceDidNotStoreFails() {
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(1L);
        bus.answer = ClanReply.refused("no such clan");

        assertTrue(writer.saveMailbox(clan).isCompletedExceptionally());
    }

    @Test
    void eachChangeAPlayerMakesNamesThemAsItsActor() {
        final UUID steve = UUID.randomUUID();
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getId()).thenReturn(1L);
        when(clan.getName()).thenReturn("Wolves");
        when(clan.getCore().getPosition()).thenReturn(null);
        final ClanMember member = new ClanMember(UUID.randomUUID(), ClanMember.MemberRank.MEMBER, "Alex");

        final List<Runnable> changes = List.of(
                () -> writer.disband(clan, steve),
                () -> writer.rename(clan, steve),
                () -> writer.removeMember(clan, member, steve),
                () -> writer.promote(clan, member, steve),
                () -> writer.demote(clan, member, steve),
                () -> writer.ally(clan, clan(2L), steve),
                () -> writer.removeAlliance(clan, clan(2L), steve),
                () -> writer.setTrust(clan, clan(2L), false, steve),
                () -> writer.enemy(clan, clan(2L), steve),
                () -> writer.removeEnemy(clan, clan(2L), steve),
                () -> writer.setCore(clan, steve),
                () -> writer.claim(clan, "world/ 1/ 2", steve),
                () -> writer.unclaim(clan, "world/ 1/ 2", steve));
        for (Runnable change : changes) {
            change.run();
            assertEquals(steve, bus.lastMutation().getActor(), bus.lastMutation().getOp().name());
        }
    }

    @Test
    void anEventThatIsNotAnOpIsRecordedByThisServer() {
        final ClanEventEntry invite = ClanEventEntry.of(ClanEventType.INVITE, clan(1L), UUID.randomUUID()).build();

        writer.record(invite);

        verify(events).record(invite);
        assertTrue(bus.requests.isEmpty());
    }

    @Test
    void aDisbandedClansQueuedPropertiesAreNeverSent() {
        final Clan clan = clan(4L);
        writer.saveProperty(clan, ClanProperty.POINTS.name(), 7);
        writer.addToProperty(clan, ClanProperty.EXPERIENCE.name(), BigDecimal.TEN);

        writer.disband(clan, null);
        writer.flushProperties(false);

        assertEquals(List.of(ClanOp.DISBAND), bus.requests.stream()
                .map(request -> ClanMutation.fromPayload(request.getPayload()).getOp()).toList());
    }

    @Test
    void amountsAddedToAPropertyAreSummedAndSentAsAnAddition() {
        final Clan clan = clan(4L);
        writer.addToProperty(clan, ClanProperty.EXPERIENCE.name(), new BigDecimal("1.5"));
        writer.addToProperty(clan, ClanProperty.EXPERIENCE.name(), new BigDecimal("2.25"));

        writer.flushProperties(false);

        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.PROPERTIES, sent.getOp());
        assertNull(sent.getProperties());
        assertEquals(Map.of("EXPERIENCE", "3.75"), sent.getAmounts());
    }

    @Test
    void aClansSetAndAddedPropertiesGoAsOneMutation() {
        final Clan clan = clan(4L);
        writer.saveProperty(clan, ClanProperty.POINTS.name(), 7);
        writer.addToProperty(clan, ClanProperty.EXPERIENCE.name(), new BigDecimal("2"));
        writer.addToProperty(clan(5L), ClanProperty.EXPERIENCE.name(), new BigDecimal("1"));

        writer.flushProperties(false);

        assertEquals(2, bus.requests.size(), "One mutation per clan");
        final ClanMutation sent = bus.requests.stream().map(request -> ClanMutation.fromPayload(request.getPayload()))
                .filter(mutation -> mutation.getClan() == 4L).findFirst().orElseThrow();
        assertEquals(ClanOp.PROPERTIES, sent.getOp());
        assertEquals(Map.of("POINTS", "7"), sent.getProperties());
        assertEquals(Map.of("EXPERIENCE", "2"), sent.getAmounts());
    }

    @Test
    void aCampPermissionNamesItsScopeRankAndAction() {
        writer.setCampPermission(6L, new CampGrant(CampGrant.Scope.RANK_CONSTRUCTION, ClanMember.MemberRank.MEMBER, "build", true));
        ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.CAMP_PERMISSION, sent.getOp());
        assertEquals(6L, sent.getClan());
        assertEquals("RANK_CONSTRUCTION", sent.getScope());
        assertEquals("MEMBER", sent.getRank());
        assertEquals("build", sent.getAction());
        assertTrue(sent.getFlag());

        writer.setCampPermission(6L, new CampGrant(CampGrant.Scope.ALLY_CONTAINERS, null, null, false));
        sent = bus.lastMutation();
        assertNull(sent.getRank());
        assertFalse(sent.getFlag());
    }

    @Test
    void oneDrainAsksForEveryOfflineClanAndTheServerWhoseDrainIsAppliedLearnsWhatIsLeft() {
        bus.answer = ClanReply.applied(3L, ClanDrains.encode(Map.of(1L, 640, 2L, -20)));
        assertEquals(Map.of(1L, 640, 2L, -20), writer.drainEnergy(List.of(clan(1L), clan(2L)), 9).join());
        assertEquals(1, bus.requests.size());
        final ClanMutation sent = bus.lastMutation();
        assertEquals(ClanOp.ENERGY_DRAIN, sent.getOp());
        assertEquals("9", sent.getValue());
        assertEquals(List.of(1L, 2L), sent.getClans());

        bus.answer = ClanReply.refused("another server drained this period");
        assertEquals(Map.of(), writer.drainEnergy(List.of(clan(1L)), 9).join());

        bus.answer = null;
        assertEquals(Map.of(), writer.drainEnergy(List.of(clan(1L)), 9).join());
        verify(feed, never()).refresh(anyCollection(), anySet());
    }

    @Test
    void aPillageStartsOnlyWhenTheServiceAppliesIt() {
        final Pillage pillage = new Pillage(clan(1L), clan(2L));
        pillage.setPillageFinishTime(5000L);

        assertTrue(writer.pillage(pillage).join());
        assertSent(ClanOp.PILLAGE, 1L, 2L, null, "5000");

        bus.answer = ClanReply.refused("already pillaged");
        assertFalse(writer.pillage(pillage).join());
    }

    @Test
    void aWriteNobodyAnsweredIsAskedAgainAsTheSameRequestUntilItIs() {
        final Pillage pillage = new Pillage(clan(1L), clan(2L));
        pillage.setPillageFinishTime(5000L);
        bus.silentAsks = 2;

        assertTrue(writer.pillage(pillage).join(), "The third ask was answered, so this server runs its start");
        assertEquals(3, bus.requests.size());
        final List<String> ids = bus.requests.stream()
                .map(request -> ClanMutation.fromPayload(request.getPayload()).getRequest()).distinct().toList();
        assertEquals(1, ids.size(), "Every ask names the same request, so the service applies it once");
        assertNotNull(ids.getFirst());

        writer.pillage(pillage).join();
        assertNotEquals(ids.getFirst(), bus.lastMutation().getRequest(), "Another write is another request");
    }

    @Test
    void aCreateNeverAnsweredIsLetGoWithoutReadingTheClanBack() {
        final Clan clan = clan(4L);
        when(clan.getName()).thenReturn("Wolves");
        bus.answer = null;

        assertFalse(writer.create(clan).join());
        assertEquals(3, bus.requests.size());
        verify(feed).forgetUnmade(clan);
        verify(feed, never()).refresh(anyCollection(), anySet());
    }

    @Test
    void aCreateAnsweredOnASecondAskIsKept() {
        final Clan clan = clan(4L);
        when(clan.getName()).thenReturn("Wolves");
        bus.silentAsks = 1;

        assertTrue(writer.create(clan).join());
        verify(feed, never()).forgetUnmade(clan);
    }

    @Test
    void theServicesAnswerIsTakenAsSoonAsItArrives() {
        // A transport that only completes a request once its timeout has passed
        bus.slowRequests = true;
        final Pillage pillage = new Pillage(clan(1L), clan(2L));
        pillage.setPillageFinishTime(5000L);

        assertTrue(writer.pillage(pillage).isDone());
        assertTrue(writer.drainEnergy(List.of(clan(1L)), 9).isDone());
    }

    private void assertSent(ClanOp op, long clan, Long other, String name, String value) {
        final ClanMutation sent = bus.lastMutation();
        assertEquals(op, sent.getOp());
        assertEquals(clan, sent.getClan());
        assertEquals(other, sent.getOther());
        assertEquals(name, sent.getName());
        assertEquals(value, sent.getValue());
    }

    @Test
    void theServiceStepsRanksInThePluginsOrder() {
        final List<String> pluginOrder = Arrays.stream(ClanMember.MemberRank.values())
                .sorted(Comparator.comparingInt(ClanMember.MemberRank::getPrivilege))
                .map(Enum::name)
                .toList();

        assertEquals(pluginOrder, ClanRanks.ORDER);
    }

    private static Clan clan(long id) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);
        return clan;
    }

    /** Answers every request at once with {@link #answer}, or with silence when it is null. */
    private static final class ServiceBus implements MessageBus {

        private final List<BusMessage> requests = new ArrayList<>();
        private final List<String> subscribed = new ArrayList<>();
        private ClanReply answer = ClanReply.applied(1L);
        /** When set, the next request is answered by completing this instead. */
        private CompletableFuture<List<BusMessage>> pending;
        /** When set, a request never completes, and only an ask is answered. */
        private boolean slowRequests;
        /** How many of the next requests go unanswered before {@link #answer} is given. */
        private int silentAsks;

        ClanMutation lastMutation() {
            return ClanMutation.fromPayload(requests.getLast().getPayload());
        }

        @Override
        public void publish(@NotNull BusMessage message) {
        }

        @Override
        public @NotNull CompletableFuture<List<BusMessage>> request(@NotNull BusMessage message, @NotNull Duration timeout) {
            requests.add(message);
            if (slowRequests) {
                return new CompletableFuture<>();
            }
            if (pending != null) {
                final CompletableFuture<List<BusMessage>> next = pending;
                pending = null;
                return next;
            }
            if (answer == null || silentAsks-- > 0) {
                return CompletableFuture.completedFuture(List.of());
            }
            final Map<String, String> payload = answer.toPayload();
            return CompletableFuture.completedFuture(List.of(message.replyWith(payload)));
        }

        @Override
        public @NotNull CompletableFuture<Optional<BusMessage>> ask(@NotNull BusMessage message,
                                                                   @NotNull Duration timeout) {
            if (!slowRequests) {
                return MessageBus.super.ask(message, timeout);
            }
            requests.add(message);
            return CompletableFuture.completedFuture(Optional.of(message.replyWith(answer.toPayload())));
        }

        @Override
        public void subscribe(@NotNull String topic, @NotNull Consumer<BusMessage> handler) {
            subscribed.add(topic);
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
