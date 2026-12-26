package me.mykindos.betterpvp.core.world.construction;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlacedStructureTest {

    private static final long MINUTE = 60_000;

    private static PlacedStructure structure(StructureCondition condition) {
        return new PlacedStructure(UUID.randomUUID(), "great_hall", new StructurePosition(1, 64, 2, 1), condition);
    }

    private static Job job(JobKind kind) {
        return Job.start(kind, Duration.ofMinutes(10), ResourceCost.NONE, 1, 0);
    }

    @Test
    void ac21_aStructureWithNoJobShowsItsCondition() {
        assertEquals(StructureStatus.ACTIVE, structure(StructureCondition.ACTIVE).status(0));
        assertEquals(StructureStatus.NEEDS_REPAIR, structure(StructureCondition.NEEDS_REPAIR).status(0));
    }

    @Test
    void ac21_aBuildRisesThenWaitsToBeClaimed() {
        final PlacedStructure built = structure(StructureCondition.UNDER_CONSTRUCTION);
        built.setJob(job(JobKind.BUILD));

        assertEquals(StructureStatus.UNDER_CONSTRUCTION, built.status(MINUTE));
        assertEquals(StructureStatus.READY_TO_CLAIM, built.status(10 * MINUTE));
    }

    @Test
    void ac21_advancingLeavesItStandingButNotUsable() {
        final PlacedStructure advancing = structure(StructureCondition.ACTIVE);
        advancing.setJob(job(JobKind.ADVANCE));

        assertEquals(StructureStatus.ADVANCING, advancing.status(MINUTE));
        assertFalse(advancing.status(MINUTE).isUsable());
    }

    @Test
    void ac21_aRepairShowsWhatIsBeingRepaired() {
        final PlacedStructure broken = structure(StructureCondition.DISABLED);
        broken.setJob(job(JobKind.REPAIR));

        assertEquals(StructureStatus.DISABLED, broken.status(MINUTE));
    }

    @ParameterizedTest
    @EnumSource(value = JobKind.class, names = {"ADVANCE", "MOVE"})
    void ac1_aDisabledStructureIsDisabledWhileAnyJobButARepairRuns(JobKind kind) {
        final PlacedStructure disabled = structure(StructureCondition.DISABLED);
        disabled.setJob(job(kind));

        assertEquals(StructureStatus.DISABLED, disabled.status(MINUTE));
        assertFalse(disabled.status(MINUTE).isUsable());
        assertEquals(StructureStatus.READY_TO_CLAIM, disabled.status(10 * MINUTE), "the finished job can still be claimed");
    }

    @Test
    void ac1_aStructurePutAwayIsNotPlacedEvenWithAJobOnIt() {
        final PlacedStructure stored = structure(StructureCondition.NOT_PLACED);
        stored.setJob(job(JobKind.MOVE));

        assertEquals(StructureStatus.NOT_PLACED, stored.status(MINUTE));
    }

    @Test
    void ac21_aHeldJobIsPausedEvenOnceItsTimeIsUp() {
        final PlacedStructure built = structure(StructureCondition.UNDER_CONSTRUCTION);
        built.setJob(job(JobKind.BUILD));
        built.getJob().hold("siege", 0);

        assertEquals(StructureStatus.PAUSED, built.status(60 * MINUTE));
    }

    @Test
    void ac21_aStructurePutAwayIsNotPlacedWhateverElseIsGoingOn() {
        final PlacedStructure stored = structure(StructureCondition.NOT_PLACED);

        assertEquals(StructureStatus.NOT_PLACED, stored.status(0));
    }

    @Test
    void ac25_aHoldingSurvivesBeingWrittenDownAndReadBack() throws Exception {
        final Holding holding = new Holding();
        final PlacedStructure hall = structure(StructureCondition.UNDER_CONSTRUCTION);
        final Job job = Job.start(JobKind.BUILD, Duration.ofMinutes(10),
                ResourceCost.of(Map.of("wood", 40, "stone", 10)), 0, 5);
        job.hold("siege", 7);
        hall.setJob(job);
        hall.setStorage(Map.of("1,0,0", Arrays.asList("c3RvbmU=", null)));
        holding.getStructures().add(hall);

        final ObjectMapper mapper = new ObjectMapper();
        final Holding read = mapper.readValue(mapper.writeValueAsString(holding), Holding.class);

        assertEquals(holding, read);
        assertTrue(read.find(hall.getId()).orElseThrow().getJob().isHeld());
        assertEquals(40, read.getStructures().getFirst().getJob().getSpent().get("wood"));
    }

    @Test
    void ac25_aMoveJobKeepsItsPaceAndPositionThroughARoundTrip() throws Exception {
        final Holding holding = new Holding();
        final PlacedStructure hall = structure(StructureCondition.ACTIVE);
        hall.setStage(1);
        final Job job = Job.start(JobKind.MOVE, Duration.ofMinutes(10), ResourceCost.of(Map.of("wood", 2)), 1, 0);
        job.setRate(2.0, MINUTE);
        job.setTarget(new StructurePosition(30, 64, 5, 3));
        hall.setJob(job);
        holding.getStructures().add(hall);

        final ObjectMapper mapper = new ObjectMapper();
        final PlacedStructure read = mapper.readValue(mapper.writeValueAsString(holding), Holding.class)
                .getStructures().getFirst();

        assertEquals(hall.getPosition(), read.getPosition());
        assertEquals(1, read.getStage());
        assertEquals(StructureCondition.ACTIVE, read.getCondition());
        assertEquals(new StructurePosition(30, 64, 5, 3), read.getJob().getTarget());
        assertEquals(job.progress(4 * MINUTE), read.getJob().progress(4 * MINUTE), 1e-9);
    }

    @Test
    void aRecordWrittenBeforeStagesStillReads() throws Exception {
        final String old = "{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"hall\",\"version\":2,"
                + "\"condition\":\"ACTIVE\",\"job\":{\"kind\":\"UPGRADE\",\"targetVersion\":3}}";

        final PlacedStructure read = new ObjectMapper().readValue(old, PlacedStructure.class);

        assertEquals(2, read.getStage());
        assertEquals(JobKind.ADVANCE, read.getJob().getKind());
        assertEquals(3, read.getJob().getTargetStage());
    }

    @Test
    void whatNothingReadsIsWrittenBackAsItWas() throws Exception {
        final String saved = "{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"hall\",\"stage\":1,\"condition\":\"ACTIVE\","
                + "\"upgrades\":{\"0\":\"lantern\"},"
                + "\"job\":{\"kind\":\"ADVANCE\",\"targetStage\":2,\"upgrade\":null}}";
        final ObjectMapper mapper = new ObjectMapper();

        final PlacedStructure read = mapper.readValue(saved, PlacedStructure.class);

        assertEquals(JobKind.ADVANCE, read.getJob().getKind());
        assertEquals(mapper.readTree(saved).get("upgrades"), mapper.valueToTree(read).get("upgrades"));
    }

    @Test
    void aStructureSavedWhileFittingAnUpgradeIsFreeAndItsJobIsKept() throws Exception {
        final String saved = "{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"hall\",\"condition\":\"ACTIVE\","
                + "\"job\":{\"kind\":\"FIT_UPGRADE\",\"upgrade\":\"bell\",\"spent\":{\"amounts\":{\"wood\":5}}}}";
        final ObjectMapper mapper = new ObjectMapper();

        final PlacedStructure read = mapper.readValue(saved, PlacedStructure.class);

        assertNull(read.getJob());
        assertEquals(StructureStatus.ACTIVE, read.status(0));
        final PlacedStructure again = mapper.readValue(mapper.writeValueAsString(read), PlacedStructure.class);
        assertNull(again.getJob());
        final JsonNode upgradeJob = mapper.readTree(saved).get("job");
        final JsonNode free = mapper.valueToTree(again);
        assertEquals(upgradeJob, free.get("job"), "written where it was read from");
        assertFalse(free.has("upgradeJob"));

        again.setJob(job(JobKind.ADVANCE));
        final PlacedStructure advancing = mapper.readValue(mapper.writeValueAsString(again), PlacedStructure.class);
        assertEquals(JobKind.ADVANCE, advancing.getJob().getKind());
        assertEquals(upgradeJob, mapper.valueToTree(advancing).get("upgradeJob"), "kept beside the job that runs");
    }

    @Test
    void requirementsCountOnlyFinishedStructures() {
        final Holding holding = new Holding();
        holding.getStructures().add(structure(StructureCondition.UNDER_CONSTRUCTION));
        assertFalse(holding.hasBuilt("great_hall"));

        holding.getStructures().add(structure(StructureCondition.NEEDS_REPAIR));
        assertTrue(holding.hasBuilt("great_hall"));
    }

    @Test
    void aShareOfACostRoundsDown() {
        final ResourceCost cost = ResourceCost.of(Map.of("wood", 45, "iron", 3));

        final ResourceCost half = cost.share(0.5);

        assertEquals(22, half.get("wood"));
        assertEquals(1, half.get("iron"));
        assertTrue(ResourceCost.NONE.isFree());
        assertEquals(90, cost.plus(cost).get("wood"));
    }
}
