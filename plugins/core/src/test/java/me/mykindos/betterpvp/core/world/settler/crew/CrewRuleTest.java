package me.mykindos.betterpvp.core.world.settler.crew;

import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static me.mykindos.betterpvp.core.world.settler.crew.CrewFixture.CAMP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrewRuleTest {

    private final CrewFixture fixture = new CrewFixture();
    private final CrewRule rule = fixture.rule;

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    private static Job job(JobKind kind, int targetStage) {
        return Job.start(kind, Duration.ofMinutes(5), ResourceCost.NONE, targetStage, 0);
    }

    @Test
    void ac8_aJobWaitsUntilItsCrewHasItsMinimumOfWorkers() {
        final PlacedStructure hall = fixture.advancing();
        final Job job = hall.getJob();

        assertEquals(2, rule.minimum(hall, job));
        assertTrue(rule.holds(CAMP, hall, job));

        job.getStaff().add(fixture.worker(SettlerRarity.LEGENDARY).getId());
        assertTrue(rule.holds(CAMP, hall, job), "a rare Worker still counts as one");
        job.getStaff().add(fixture.worker().getId());
        assertFalse(rule.holds(CAMP, hall, job));
    }

    @Test
    void ac9_buildingAndAdvancingNeedTheStageTheyWorkToward() {
        final PlacedStructure hall = fixture.hall(0);
        assertEquals(1, rule.minimum(hall, job(JobKind.BUILD, 0)));
        assertEquals(2, rule.minimum(hall, job(JobKind.ADVANCE, 1)));
    }

    @Test
    void ac9_repairsAndMovesNeedTheStageTheStructureStandsAt() {
        final PlacedStructure hall = fixture.hall(1);
        assertEquals(2, rule.minimum(hall, job(JobKind.REPAIR, 1)));
        assertEquals(2, rule.minimum(hall, job(JobKind.MOVE, 1)));
        assertEquals(1, rule.minimum(fixture.hall(0), job(JobKind.REPAIR, 0)));
    }

    @Test
    void ac9_fittingAnUpgradeNeedsTheStageThatOffersIt() {
        final PlacedStructure hall = fixture.hall(1);
        final Job lantern = job(JobKind.FIT_UPGRADE, 0);
        lantern.setUpgrade("lantern");
        assertEquals(2, rule.minimum(hall, lantern));
    }

    @Test
    void ac9_whatTheCatalogueDoesNotKnowNeedsNothing() {
        final PlacedStructure hall = fixture.hall(0);
        final Job unknownUpgrade = job(JobKind.FIT_UPGRADE, 0);
        unknownUpgrade.setUpgrade("moat");
        assertEquals(0, rule.minimum(hall, unknownUpgrade));
        assertEquals(0, rule.minimum(hall, job(JobKind.FIT_UPGRADE, 0)), "no upgrade named");
        assertEquals(0, rule.minimum(hall, job(JobKind.ADVANCE, 5)), "a stage the type does not have");

        final PlacedStructure shed = new PlacedStructure(UUID.randomUUID(), "shed",
                new StructurePosition(0, 64, 0, 0), StructureCondition.ACTIVE);
        assertEquals(0, rule.minimum(shed, job(JobKind.BUILD, 0)));
    }

    @Test
    void ac11_leaversDoNotCountTowardTheMinimum() {
        final PlacedStructure hall = fixture.hall(0);
        final Job job = job(JobKind.BUILD, 0);
        hall.setJob(job);
        job.getStaff().add(UUID.randomUUID());

        assertTrue(rule.holds(CAMP, hall, job));
        assertEquals(List.of(), rule.crew(CAMP, job));
        assertEquals(1.0, rule.rate(CAMP, hall, job), 1e-9);
    }

    @Test
    void aStartedJobIsNeverHeldAgainAndRunsAtItsListedTimeOnceItsCrewIsGone() {
        final PlacedStructure hall = fixture.advancing();
        final Job job = hall.getJob();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        final Settler third = fixture.worker();
        job.getStaff().add(first.getId());
        fixture.applyRule(hall);
        assertTrue(job.isHeld());
        fixture.now += Duration.ofMinutes(1).toMillis();
        assertFalse(job.hasStarted(fixture.now), "it still waits for its crew");

        job.getStaff().addAll(List.of(second.getId(), third.getId()));
        fixture.applyRule(hall);
        fixture.now += 1;
        assertTrue(job.hasStarted(fixture.now));
        assertEquals(1.5, job.getRate(), 1e-9);

        fixture.settlers.remove(CAMP, first.getId());
        fixture.settlers.remove(CAMP, second.getId());
        fixture.settlers.remove(CAMP, third.getId());
        fixture.applyRule(hall);
        assertFalse(job.isHeld());
        assertEquals(1.0, job.getRate(), 1e-9);

        fixture.now += Duration.ofHours(1).toMillis();
        assertTrue(job.isDone(fixture.now));
    }

    /** The rate of a job needing {@code minimum} Workers, 1 or 2, with a crew of {@code rarities}. */
    private double rate(int minimum, SettlerRarity... rarities) {
        final PlacedStructure hall = fixture.hall(0);
        final Job job = job(JobKind.BUILD, minimum - 1);
        for (SettlerRarity rarity : rarities) {
            job.getStaff().add(fixture.worker(rarity).getId());
        }
        return rule.rate(CAMP, hall, job);
    }

    @Test
    void eachExtraWorkerAddsHalfItsStrengthUpToFourTimesTheSpeed() {
        fixture.site.numbers = new CrewNumbers(5, 4.0, 0.5, Map.of(SettlerRarity.UNCOMMON, 1.25,
                SettlerRarity.RARE, 1.6, SettlerRarity.LEGENDARY, 2.2));

        assertEquals(1.0, rate(1, SettlerRarity.COMMON), 1e-9);
        assertEquals(2.0, rate(1, SettlerRarity.COMMON, SettlerRarity.COMMON, SettlerRarity.COMMON), 1e-9);
        assertEquals(1.0, rate(2, SettlerRarity.COMMON, SettlerRarity.COMMON), 1e-9);
        assertEquals(1.625, rate(2, SettlerRarity.COMMON, SettlerRarity.UNCOMMON, SettlerRarity.COMMON), 1e-9);
        assertEquals(1.6, rate(1, SettlerRarity.LEGENDARY), 1e-9, "a rare Worker is faster than a common one alone");
        assertEquals(4.0, rate(1, SettlerRarity.LEGENDARY, SettlerRarity.LEGENDARY, SettlerRarity.LEGENDARY,
                SettlerRarity.LEGENDARY, SettlerRarity.LEGENDARY), 1e-9);
    }
}
