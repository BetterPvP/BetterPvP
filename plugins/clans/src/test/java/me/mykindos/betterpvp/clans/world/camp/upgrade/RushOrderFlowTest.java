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
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampCoins;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionResult;
import me.mykindos.betterpvp.core.world.construction.ConstructionService;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A Rush Order from the member's coins to a finished job: its price from the shipped numbers, the charge, the refund
 * when the job can't be finished, the daily cooldown and every refusal.
 */
class RushOrderFlowTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final long NOW = 10_000_000L;

    private PluginHarness<Clans, ClansComponent> harness;
    private final CampUpgrades upgrades = mock(CampUpgrades.class);
    private final CampStore store = mock(CampStore.class);
    private final ClanManager clanManager = mock(ClanManager.class);
    private final ConstructionService construction = mock(ConstructionService.class);
    private final StructureStatusTracker tracker = mock(StructureStatusTracker.class);
    private final CampCoins coins = mock(CampCoins.class);
    private final Camp camp = new Camp();
    private RushOrder rush;
    private PlayerMock member;
    private PlacedStructure workshop;
    private Worksite worksite;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        member = harness.join("Member");
        balance(10_000);
        final CampConfig config = MenuProbe.build(CampConfig.class, harness.getPlugin());
        rush = MenuProbe.buildExactly(RushOrder.class, upgrades, config, store, harness.getClientManager(),
                clanManager, construction, tracker, coins);
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(7L);
        when(clanManager.getClanByPlayer(member)).thenReturn(Optional.of(clan));
        when(upgrades.has(CAMP, CampStructures.WORKSHOP, RushOrder.ID)).thenReturn(true);
        when(store.cached(7)).thenReturn(Optional.of(camp));
        when(tracker.now()).thenReturn(NOW);
        when(coins.take(any(), anyLong(), any())).thenReturn(CompletableFuture.completedFuture(true));
        workshop = new PlacedStructure(UUID.randomUUID(), CampStructures.WORKSHOP, new StructurePosition(0, 64, 0, 0),
                StructureCondition.UNDER_CONSTRUCTION);
        workshop.setJob(Job.start(JobKind.BUILD, Duration.ofMinutes(10), ResourceCost.NONE, 0, NOW));
        worksite = new Worksite(CAMP, mock(ConstructionSite.class), camp.getHolding(), member.getWorld());
        when(construction.finish(member.getWorld(), workshop.getId())).thenReturn(ConstructionResult.done(workshop));
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theCampsNumbersPriceEachMinuteLeftWithAFloor() {
        assertEquals(200, rush.price(workshop.getJob(), NOW), "Ten minutes at 20 a minute");
        assertEquals(100, rush.price(Job.start(JobKind.BUILD, Duration.ofSeconds(30), ResourceCost.NONE, 0, NOW), NOW),
                "Never under the floor");
    }

    @Test
    void aRushChargesTheMemberFinishesTheJobAndStartsTheCooldown() {
        final ConstructionResult result = rush.rush(member, worksite, workshop).join();

        assertTrue(result.isSuccess());
        verify(coins).take(member, 200, "camp.rush");
        verify(construction).finish(member.getWorld(), workshop.getId());
        assertEquals(NOW, camp.getRushedAt());
        verify(store).changed(7);
        assertEquals(Duration.ofDays(1).toMillis(), rush.cooldownLeft(CAMP, NOW));
    }

    @Test
    void aJobThatCannotBeFinishedGivesTheCoinsBack() {
        when(construction.finish(member.getWorld(), workshop.getId()))
                .thenReturn(ConstructionResult.refused("core.construction.busy"));

        assertFalse(rush.rush(member, worksite, workshop).join().isSuccess());

        verify(coins).give(member, 200);
        assertEquals(0, camp.getRushedAt());
    }

    @Test
    void aChargeThatDoesNotLandFinishesNothing() {
        when(coins.take(any(), anyLong(), any())).thenReturn(CompletableFuture.completedFuture(false));

        final ConstructionResult result = rush.rush(member, worksite, workshop).join();

        assertEquals("clans.camp.upgrade.rush_order.cannot_afford", key(result.getReason()));
        verify(construction, never()).finish(any(), any());
    }

    @Test
    void eachRefusalSaysWhy() {
        balance(50);
        assertEquals("clans.camp.upgrade.rush_order.cannot_afford", problem());

        camp.setRushedAt(NOW - 1000);
        assertEquals("clans.camp.upgrade.rush_order.cooldown", problem());

        workshop.setJob(null);
        assertEquals("core.construction.nothing_to_finish", problem());

        when(upgrades.has(CAMP, CampStructures.WORKSHOP, RushOrder.ID)).thenReturn(false);
        assertEquals("clans.camp.upgrade.rush_order.inactive", problem());

        when(clanManager.getClanByPlayer(member)).thenReturn(Optional.empty());
        assertEquals("clans.camp.hall.members_only", problem());
        assertFalse(rush.rush(member, worksite, workshop).join().isSuccess());
        verify(coins, never()).take(any(), anyLong(), any());
    }

    private String problem() {
        return key(rush.problem(member, CAMP, workshop).orElseThrow());
    }

    private void balance(int coins) {
        harness.client(member).getGamer().getProperties().put(GamerProperty.BALANCE.name(), coins);
    }

    private static String key(Component reason) {
        return ((TranslatableComponent) reason).key();
    }

}
