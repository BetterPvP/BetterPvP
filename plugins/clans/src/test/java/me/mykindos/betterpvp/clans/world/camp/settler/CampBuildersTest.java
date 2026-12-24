package me.mykindos.betterpvp.clans.world.camp.settler;

import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.crew.BuilderStats;
import me.mykindos.betterpvp.core.world.settler.crew.CrewLimits;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a camp's Builders bring, with the shipped settlers.yml. */
class CampBuildersTest {

    private static final Job PLAIN = job(JobKind.BUILD, Map.of(), Duration.ofMinutes(1));

    private final SettlerConfig config = ShippedSettlers.config();
    private final CampBuilders builders = new CampBuilders(config);

    private static Settler builder(SettlerRarity rarity, String trade) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setRarity(rarity);
        settler.setProfession(CampProfessions.BUILDER);
        settler.setSpecialty(trade);
        return settler;
    }

    private static Settler builder() {
        return builder(SettlerRarity.COMMON, null);
    }

    private static Job job(JobKind kind, Map<String, Integer> cost, Duration duration) {
        return Job.start(kind, duration, ResourceCost.of(cost), 0, 0);
    }

    private BuilderStats alone(Settler settler, Job job) {
        return builders.stats(settler, job);
    }

    private double speed(Settler settler, Job job) {
        return alone(settler, job).getSpeed();
    }

    @Test
    void ac5_eachRarityBringsItsWorkforceSpeedAndEfficiency() {
        final Map<SettlerRarity, BuilderStats> prd = Map.of(
                SettlerRarity.COMMON, new BuilderStats(2, 1.0, 0.50, null, Set.of()),
                SettlerRarity.UNCOMMON, new BuilderStats(3, 1.25, 0.60, null, Set.of()),
                SettlerRarity.RARE, new BuilderStats(4, 1.6, 0.75, null, Set.of()),
                SettlerRarity.LEGENDARY, new BuilderStats(6, 2.2, 0.90, null, Set.of()));
        prd.forEach((rarity, expected) -> {
            final BuilderStats stats = alone(builder(rarity, null), PLAIN);
            assertEquals(expected.getWorkforce(), stats.getWorkforce(), rarity.name());
            assertEquals(expected.getSpeed(), stats.getSpeed(), 1e-9, rarity.name());
            assertEquals(expected.getEfficiency(), stats.getEfficiency(), 1e-9, rarity.name());
        });
    }

    @Test
    void ac6_aTradeSpeedsUpTheJobsMostlyOfItsResource() {
        final Job stone = job(JobKind.BUILD, Map.of("stone", 10, "wood", 5), Duration.ofMinutes(10));
        final Job wood = job(JobKind.BUILD, Map.of("stone", 5, "wood", 10), Duration.ofMinutes(10));
        final Job iron = job(JobKind.REPAIR, Map.of("iron", 10, "wood", 3), Duration.ofMinutes(10));

        assertEquals(1.5, speed(builder(SettlerRarity.COMMON, CampProfessions.MASON), stone), 1e-9);
        assertEquals(1.0, speed(builder(SettlerRarity.COMMON, CampProfessions.MASON), wood), 1e-9);
        assertEquals(1.5, speed(builder(SettlerRarity.COMMON, CampProfessions.CARPENTER), wood), 1e-9);
        assertEquals(1.0, speed(builder(SettlerRarity.COMMON, CampProfessions.CARPENTER), stone), 1e-9);
        assertEquals(1.5, speed(builder(SettlerRarity.COMMON, CampProfessions.SMITH), iron), 1e-9);
        assertEquals(2.2 * 1.5, speed(builder(SettlerRarity.LEGENDARY, CampProfessions.MASON), stone), 1e-9);
    }

    @Test
    void ac6_aTieIsNoOneResource() {
        assertFalse(CampBuilders.mostly(job(JobKind.BUILD, Map.of("wood", 5, "stone", 5), Duration.ZERO), "wood"));
        assertTrue(CampBuilders.mostly(job(JobKind.BUILD, Map.of("wood", 6, "stone", 5), Duration.ZERO), "wood"));
        assertFalse(CampBuilders.mostly(job(JobKind.BUILD, Map.of(), Duration.ZERO), "wood"));
    }

    @Test
    void ac6_aLaborerBringsExtraWorkforceAndNoSpecialty() {
        final Settler laborer = builder(SettlerRarity.COMMON, CampProfessions.LABORER);
        for (String resource : List.of("stone", "wood", "iron")) {
            final BuilderStats stats = alone(laborer, job(JobKind.BUILD, Map.of(resource, 10), Duration.ofMinutes(1)));
            assertEquals(3, stats.getWorkforce());
            assertEquals(1.0, stats.getSpeed(), 1e-9);
        }
    }

    @Test
    void ac7_compatibleTradesGoBothWays() {
        final Map<String, Set<String>> compatible = Map.of(
                CampProfessions.MASON, Set.of(CampProfessions.CARPENTER, CampProfessions.SMITH),
                CampProfessions.CARPENTER, Set.of(CampProfessions.MASON, CampProfessions.LABORER),
                CampProfessions.SMITH, Set.of(CampProfessions.MASON),
                CampProfessions.LABORER, Set.of(CampProfessions.CARPENTER));
        compatible.forEach((trade, with) -> {
            final BuilderStats stats = alone(builder(SettlerRarity.COMMON, trade), PLAIN);
            assertEquals(trade, stats.getTrade());
            assertEquals(with, stats.getCompatible(), trade);
        });
        assertTrue(alone(builder(), PLAIN).getCompatible().isEmpty());
        assertNull(alone(builder(), PLAIN).getTrade());
    }

    @Test
    void ac7_theShippedCrewLimitsAreThePrds() {
        final CrewLimits limits = config.getCrewLimits();
        assertEquals(5, limits.getMaxSize());
        assertEquals(4.0, limits.getMaxSpeed(), 1e-9);
        assertEquals(Map.of(SettlerRarity.RARE, 2, SettlerRarity.LEGENDARY, 1), limits.getPerRarity());
        assertEquals(0.10, limits.getCompatibleBonus(), 1e-9);
    }

}
