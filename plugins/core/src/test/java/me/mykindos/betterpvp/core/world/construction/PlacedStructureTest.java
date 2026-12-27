package me.mykindos.betterpvp.core.world.construction;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
        return Job.start(kind, Duration.ofMinutes(10), ResourceCost.NONE, 0);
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
    void ac21_aRepairShowsWhatIsBeingRepaired() {
        final PlacedStructure broken = structure(StructureCondition.DISABLED);
        broken.setJob(job(JobKind.REPAIR));

        assertEquals(StructureStatus.DISABLED, broken.status(MINUTE));
    }

    @Test
    void ac1_aDisabledStructureIsDisabledWhileItIsMoved() {
        final PlacedStructure disabled = structure(StructureCondition.DISABLED);
        disabled.setJob(job(JobKind.MOVE));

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
                ResourceCost.of(Map.of("wood", 40, "stone", 10)), 5);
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
        final Job job = Job.start(JobKind.MOVE, Duration.ofMinutes(10), ResourceCost.of(Map.of("wood", 2)), 0);
        job.setRate(2.0, MINUTE);
        job.setTarget(new StructurePosition(30, 64, 5, 3));
        hall.setJob(job);
        holding.getStructures().add(hall);

        final ObjectMapper mapper = new ObjectMapper();
        final PlacedStructure read = mapper.readValue(mapper.writeValueAsString(holding), Holding.class)
                .getStructures().getFirst();

        assertEquals(hall.getPosition(), read.getPosition());
        assertEquals(StructureCondition.ACTIVE, read.getCondition());
        assertEquals(new StructurePosition(30, 64, 5, 3), read.getJob().getTarget());
        assertEquals(job.progress(4 * MINUTE), read.getJob().progress(4 * MINUTE), 1e-9);
    }

    @Test
    void whatNothingReadsIsWrittenBackAsItWas() throws Exception {
        final String saved = "{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"hall\",\"stage\":2,\"condition\":\"ACTIVE\","
                + "\"upgrades\":{\"0\":\"lantern\"},"
                + "\"job\":{\"kind\":\"MOVE\",\"targetStage\":2,\"upgrade\":null}}";
        final ObjectMapper mapper = new ObjectMapper();

        final PlacedStructure read = mapper.readValue(saved, PlacedStructure.class);

        assertEquals(JobKind.MOVE, read.getJob().getKind());
        final JsonNode written = mapper.valueToTree(read);
        assertEquals(mapper.readTree(saved).get("upgrades"), written.get("upgrades"));
        assertEquals(2, written.get("stage").asInt());
    }

    @ParameterizedTest
    @CsvSource({"FIT_UPGRADE, upgradeJob", "ADVANCE, advanceJob", "UPGRADE, advanceJob"})
    void aStructureSavedWithAJobNothingRunsIsFreeAndTheJobIsKept(String kind, String keptAs) throws Exception {
        final String saved = "{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"hall\",\"condition\":\"ACTIVE\","
                + "\"job\":{\"kind\":\"" + kind + "\",\"targetStage\":1,\"spent\":{\"amounts\":{\"wood\":5}}}}";
        final ObjectMapper mapper = new ObjectMapper();
        final JsonNode job = mapper.readTree(saved).get("job");

        final PlacedStructure read = mapper.readValue(saved, PlacedStructure.class);

        assertNull(read.getJob());
        assertEquals(StructureStatus.ACTIVE, read.status(0));
        final PlacedStructure again = mapper.readValue(mapper.writeValueAsString(read), PlacedStructure.class);
        assertNull(again.getJob());
        final JsonNode free = mapper.valueToTree(again);
        assertEquals(job, free.get("job"), "written where it was read from");
        assertFalse(free.has(keptAs));

        again.setJob(job(JobKind.MOVE));
        final PlacedStructure moving = mapper.readValue(mapper.writeValueAsString(again), PlacedStructure.class);
        assertEquals(JobKind.MOVE, moving.getJob().getKind());
        moving.setJob(null);
        assertEquals(job, mapper.valueToTree(moving).get(keptAs), "still kept once the other job is over");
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
