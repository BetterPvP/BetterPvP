package me.mykindos.betterpvp.clans.world.camp.upgrade;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.construction.ConstructionResult;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureClaimedEvent;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.StructureType;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.World;
import org.bukkit.event.player.PlayerJoinEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Build Queue holds one advance or repair while a job runs, starts it as whoever queued it once the next job is
 * claimed, and tells the camp when it had to be dropped.
 */
class BuildQueueFlowTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final long NOW = 10_000_000L;

    private PluginHarness<Clans, ClansComponent> harness;
    private final CampUpgrades upgrades = mock(CampUpgrades.class);
    private final CampStore store = mock(CampStore.class);
    private final Camps camps = mock(Camps.class);
    private final ClanManager clanManager = mock(ClanManager.class);
    private final ConstructionService construction = mock(ConstructionService.class);
    private final StructureStatusTracker tracker = mock(StructureStatusTracker.class);
    private final Camp camp = new Camp();
    private StructureCatalogue catalogue;
    private BuildQueue queue;
    private PlayerMock member;
    private World world;
    private PlacedStructure workshop;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        member = harness.join("Member");
        world = member.getWorld();
        catalogue = new StructureCatalogue();
        MenuProbe.build(CampStructures.class, MenuProbe.build(CampConfig.class, harness.getPlugin()), catalogue, upgrades);
        queue = MenuProbe.buildExactly(BuildQueue.class, harness.getPlugin(), upgrades, store, camps, clanManager,
                construction, tracker, catalogue);
        workshop = new PlacedStructure(UUID.randomUUID(), CampStructures.WORKSHOP, new StructurePosition(0, 64, 0, 0),
                StructureCondition.ACTIVE);
        camp.getHolding().getStructures().add(workshop);
        when(store.cached(7)).thenReturn(Optional.of(camp));
        when(upgrades.has(CAMP, CampStructures.WORKSHOP, BuildQueue.ID)).thenReturn(true);
        when(tracker.now()).thenReturn(NOW);
        final Clan clan = mock(Clan.class);
        when(clan.getMembersAsPlayers()).thenReturn(List.of(member));
        when(clanManager.getClanById(7L)).thenReturn(Optional.of(clan));
        drain();
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void anIdleStructureQueuesAnAdvanceWhileItWorksAndARepairWhileItIsBroken() {
        final StructureType type = catalogue.find(CampStructures.WORKSHOP).orElseThrow();

        assertEquals(Optional.of(ConstructionAction.ADVANCE), BuildQueue.queueable(workshop, type));
        workshop.setCondition(StructureCondition.NEEDS_REPAIR);
        assertEquals(Optional.of(ConstructionAction.REPAIR), BuildQueue.queueable(workshop, type));
        workshop.setJob(Job.start(JobKind.REPAIR, Duration.ofMinutes(5), ResourceCost.NONE, 0, NOW));
        assertEquals(Optional.empty(), BuildQueue.queueable(workshop, type), "Not while it has a job");
        workshop.setJob(null);
        workshop.setCondition(StructureCondition.ACTIVE);
        workshop.setStage(type.getStages().size() - 1);
        assertEquals(Optional.empty(), BuildQueue.queueable(workshop, type), "Nothing past its last stage");
    }

    @Test
    void anotherStructuresJobKeepsTheCampBusy() {
        final PlacedStructure dock = new PlacedStructure(UUID.randomUUID(), CampStructures.DOCK,
                new StructurePosition(0, 64, 0, 0), StructureCondition.ACTIVE);
        final Holding holding = camp.getHolding();
        holding.getStructures().add(dock);
        assertFalse(BuildQueue.busyElsewhere(holding, workshop.getId()));

        dock.setJob(Job.start(JobKind.BUILD, Duration.ofMinutes(5), ResourceCost.NONE, 0, NOW));
        assertTrue(BuildQueue.busyElsewhere(holding, workshop.getId()));
        assertFalse(BuildQueue.busyElsewhere(holding, dock.getId()), "Its own job doesn't count");
    }

    @Test
    void theCampHoldsOneQueuedActionUntilItIsCleared() {
        assertTrue(queue.queue(member, CAMP, workshop, ConstructionAction.ADVANCE));
        assertFalse(queue.queue(member, CAMP, workshop, ConstructionAction.REPAIR), "Only one at a time");
        assertEquals(ConstructionAction.ADVANCE, queue.queued(CAMP).orElseThrow().getAction());
        assertTrue(textOf(queue.describe(queue.queued(CAMP).orElseThrow()))
                .contains("clans.camp.upgrade.build_queue.action.advance"));

        assertEquals(workshop.getId(), queue.clear(CAMP).getStructure());
        assertNull(queue.clear(CAMP));
        assertTrue(queue.queued(CAMP).isEmpty());
    }

    @Test
    void claimingTheNextJobStartsTheQueuedOneAsWhoeverQueuedIt() {
        queue.queue(member, CAMP, workshop, ConstructionAction.ADVANCE);
        when(construction.advance(member, world, workshop.getId())).thenReturn(ConstructionResult.done(workshop));

        claim();

        verify(construction).advance(member, world, workshop.getId());
        assertTrue(queue.queued(CAMP).isEmpty());
        assertEquals(List.of("clans.camp.upgrade.build_queue.started"), drain());
    }

    @Test
    void aQueuerWhoLeftStillHasTheirRepairStarted() {
        camp.setQueuedAction(new QueuedAction(workshop.getId(), CampStructures.WORKSHOP, ConstructionAction.REPAIR,
                UUID.randomUUID()));
        when(construction.repair(world, workshop.getId())).thenReturn(ConstructionResult.done(workshop));

        claim();

        verify(construction).repair(world, workshop.getId());
    }

    @Test
    void anActionThatCannotStartIsDroppedAndTheCampIsTold() {
        queue.queue(member, CAMP, workshop, ConstructionAction.ADVANCE);
        when(construction.advance(member, world, workshop.getId()))
                .thenReturn(ConstructionResult.refused("core.construction.cannot_afford"));

        claim();

        final QueuedAction dropped = camp.getDroppedAction();
        assertEquals(NOW, dropped.getDroppedAt());
        assertTrue(dropped.getTold().contains(member.getUniqueId()), "Told while online");
        assertEquals(List.of("clans.camp.upgrade.build_queue.dropped"), drain());
    }

    @Test
    void aMemberWhoMissedTheDropHearsAboutItOnArrivingOnce() {
        final QueuedAction dropped = new QueuedAction(workshop.getId(), CampStructures.WORKSHOP,
                ConstructionAction.ADVANCE, member.getUniqueId());
        dropped.setDroppedAt(NOW - 1000);
        camp.setDroppedAction(dropped);
        when(camps.isMember(member, world)).thenReturn(true);
        when(camps.clanOf(world)).thenReturn(OptionalLong.of(7));

        arrive();
        assertEquals(List.of("clans.camp.upgrade.build_queue.dropped_notice"), drain());

        arrive();
        assertEquals(List.of(), drain(), "Only once");
    }

    @Test
    void aClaimElsewhereOrWithoutTheUpgradeStartsNothing() {
        queue.queue(member, CAMP, workshop, ConstructionAction.ADVANCE);

        new StructureClaimedEvent(SiteKey.of("island", 7L), world, workshop, finishedJob(), member).callEvent();
        when(upgrades.has(CAMP, CampStructures.WORKSHOP, BuildQueue.ID)).thenReturn(false);
        claim();

        verify(construction, never()).advance(any(), any(), any());
        assertTrue(queue.queued(CAMP).isPresent());
    }

    private void claim() {
        queue.onClaim(new StructureClaimedEvent(CAMP, world, workshop, finishedJob(), member));
        harness.tick();
    }

    private void arrive() {
        queue.onJoin(new PlayerJoinEvent(member, Component.empty()));
        harness.getServer().getScheduler().performTicks(40);
    }

    private static Job finishedJob() {
        return Job.start(JobKind.BUILD, Duration.ZERO, ResourceCost.NONE, 0, NOW);
    }

    /** The translation keys of what the member was told since last asked, looking inside chat icon lines. */
    private List<String> drain() {
        final List<String> keys = new ArrayList<>();
        Component next;
        while ((next = member.nextComponentMessage()) != null) {
            findKey(next).ifPresent(keys::add);
        }
        return keys;
    }

    private static Optional<String> findKey(Component component) {
        if (component instanceof TranslatableComponent translatable
                && translatable.key().startsWith("clans.camp.upgrade.build_queue.")) {
            return Optional.of(translatable.key());
        }
        return component.children().stream().map(BuildQueueFlowTest::findKey).flatMap(Optional::stream).findFirst();
    }

    private static String textOf(Component component) {
        final StringBuilder text = new StringBuilder();
        if (component instanceof TranslatableComponent translatable) {
            text.append(translatable.key());
            translatable.arguments().forEach(argument -> text.append(' ').append(textOf(argument.asComponent())));
        }
        component.children().forEach(child -> text.append(textOf(child)));
        return text.toString();
    }

}
