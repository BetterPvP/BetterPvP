package me.mykindos.betterpvp.core.world.settler.crew;

import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.construction.Job;
import me.mykindos.betterpvp.core.world.construction.JobKind;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureStatus;
import me.mykindos.betterpvp.core.world.construction.StructureStatusChangeEvent;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.core.world.settler.crew.CrewFixture.CAMP;
import static me.mykindos.betterpvp.core.world.settler.crew.CrewFixture.reason;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrewServiceTest {

    private final CrewFixture fixture = new CrewFixture();
    private final CrewService crews = fixture.crews;

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    /** A hall whose build ran out of time at {@code now}, waiting to be claimed. */
    private PlacedStructure finishedHall() {
        final PlacedStructure hall = fixture.hall(0);
        hall.setJob(Job.start(JobKind.BUILD, Duration.ofMillis(1_000), ResourceCost.NONE, 0, 0));
        return hall;
    }

    /** Puts {@code settler} on {@code structure}'s crew without the checks, as a crew saved before would be. */
    private void onCrew(PlacedStructure structure, Settler settler) {
        fixture.settlers.assign(CAMP, settler.getId(), structure.getId().toString());
        structure.getJob().getStaff().add(settler.getId());
    }

    @Test
    void ac1_aWorkerJoinsAJobWaitingForItsFirstCrewRunningOrPaused() {
        final PlacedStructure hall = fixture.advancing();
        fixture.applyRule(hall);
        assertTrue(hall.getJob().isHeld());
        assertEquals("done", reason(fixture.enlist(hall, fixture.worker())), "waiting for its first crew");

        assertEquals("done", reason(fixture.enlist(hall, fixture.worker())));
        fixture.applyRule(hall);
        assertFalse(hall.getJob().isHeld());
        assertEquals("done", reason(fixture.enlist(hall, fixture.worker())), "running");

        hall.getJob().hold("siege", fixture.now);
        assertEquals("done", reason(fixture.enlist(hall, fixture.worker())), "paused");
    }

    @Test
    void ac1_noJobOrAJobWhoseTimeIsUpIsRefused() {
        final Settler worker = fixture.worker();
        assertEquals("core.settler.crew.no_job", reason(fixture.enlist(fixture.hall(0), worker)));
        assertEquals("core.settler.crew.no_job", reason(fixture.enlist(finishedHall(), worker)));
        assertEquals("core.settler.crew.no_job",
                reason(crews.enlist(fixture.worksite, UUID.randomUUID(), worker.getId())));
        assertNull(worker.getAssignment());
    }

    @Test
    void ac2_onlyWorkerOnTheRosterCanJoin() {
        final PlacedStructure hall = fixture.advancing();
        assertEquals("core.settler.crew.not_worker", reason(fixture.enlist(hall, fixture.settler(SettlerKind.RESIDENT))));
        assertEquals("core.settler.not_found",
                reason(crews.enlist(fixture.worksite, hall.getId(), UUID.randomUUID())));
        assertTrue(hall.getJob().getStaff().isEmpty());
    }

    @Test
    void ac3_aWorkerAlreadyOnThisCrewOrBusyElsewhereIsRefused() {
        final PlacedStructure hall = fixture.advancing();
        final Settler worker = fixture.worker();
        fixture.enlist(hall, worker);
        assertEquals("core.settler.crew.already_on", reason(fixture.enlist(hall, worker)));

        final PlacedStructure other = fixture.advancing();
        fixture.applyRule(hall);
        assertTrue(hall.getJob().isHeld(), "its own job is paused");
        assertEquals("core.settler.crew.busy", reason(fixture.enlist(other, worker)));
        assertEquals(List.of(worker.getId()), hall.getJob().getStaff());
        assertTrue(other.getJob().getStaff().isEmpty());
    }

    @Test
    void ac4_aFullCrewIsRefused() {
        fixture.site.numbers = new CrewNumbers(2, 4.0, 0.5, Map.of());
        final PlacedStructure hall = fixture.advancing();
        fixture.enlist(hall, fixture.worker());
        fixture.enlist(hall, fixture.worker());

        assertEquals("core.settler.crew.full", reason(fixture.enlist(hall, fixture.worker())));
        assertEquals(2, hall.getJob().getStaff().size());
    }

    @Test
    void ac4_aSiteWithNoLimitsHasNone() {
        final PlacedStructure hall = fixture.advancing();
        for (int i = 0; i < 10; i++) {
            assertEquals("done", reason(fixture.enlist(hall, fixture.worker(SettlerRarity.LEGENDARY))));
        }
        assertEquals(10, hall.getJob().getStaff().size());
    }

    @Test
    void ac6_aWorkerThatJoinsIsWorkingOnTheStaffWrittenDownAndTheRulesApplied() {
        final PlacedStructure hall = fixture.advancing();
        final Settler worker = fixture.worker();
        final int before = fixture.site.changes;

        assertEquals("done", reason(fixture.enlist(hall, worker)));

        assertEquals(SettlerState.WORKING, worker.getState());
        assertEquals(hall.getId().toString(), worker.getAssignment());
        assertEquals(List.of(worker.getId()), hall.getJob().getStaff());
        assertTrue(fixture.site.changes > before);
        verify(fixture.constructionSite).changed(CAMP);
        verify(fixture.tracker).refresh(fixture.worksite);
    }

    @Test
    void ac7_joiningForAPlayerNeedsTheAssignPermission() {
        final PlacedStructure hall = fixture.advancing();
        final Player player = mock(Player.class);
        final Settler worker = fixture.worker();
        fixture.site.allowed = false;

        assertEquals("core.settler.not_allowed", reason(crews.join(player, fixture.world, hall.getId(), worker.getId())));
        assertTrue(hall.getJob().getStaff().isEmpty());
        assertEquals("done", reason(fixture.enlist(hall, worker)), "the site's own enlisting checks nothing");

        fixture.site.allowed = true;
        assertEquals("done", reason(crews.join(player, fixture.world, hall.getId(), fixture.worker().getId())));
    }

    @Test
    void ac7_joiningWhereNothingIsLoadedIsRefused() {
        final PlacedStructure hall = fixture.advancing();
        final Settler worker = fixture.worker();
        final World elsewhere = mock(World.class);
        when(fixture.sites.worksite(elsewhere)).thenReturn(Optional.empty());
        assertEquals("core.settler.not_loaded",
                reason(crews.join(mock(Player.class), elsewhere, hall.getId(), worker.getId())));
    }

    @Test
    void ac7_joiningWhereTheRosterIsNotLoadedIsRefusedAsNotLoaded() {
        final PlacedStructure hall = fixture.advancing();
        final Settler worker = fixture.worker();
        fixture.site.loaded = false;
        assertEquals("core.settler.not_loaded", reason(fixture.enlist(hall, worker)));
    }

    @Test
    void ac17_aWorkerOnARunningJobStaysUntilItEnds() {
        final PlacedStructure hall = fixture.advancing();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        fixture.enlist(hall, first);
        fixture.enlist(hall, second);
        fixture.applyRule(hall);
        assertFalse(hall.getJob().isHeld());

        assertEquals("core.settler.job_running", reason(fixture.settlers.unassign(CAMP, first.getId())));
        assertEquals("core.settler.job_running", reason(fixture.settlers.dismiss(CAMP, first.getId())));
        assertEquals(hall.getId().toString(), first.getAssignment());
    }

    @Test
    void ac17_aWorkerOnAPausedOrWaitingJobCanBeTakenOffOrDismissed() {
        final PlacedStructure hall = fixture.advancing();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        fixture.enlist(hall, first);
        fixture.applyRule(hall);
        assertTrue(hall.getJob().isHeld(), "waiting for enough Workers");
        assertEquals("done", reason(fixture.settlers.dismiss(CAMP, first.getId())));

        fixture.enlist(hall, fixture.worker());
        fixture.enlist(hall, second);
        fixture.applyRule(hall);
        hall.getJob().hold("siege", fixture.now);
        assertEquals("done", reason(fixture.settlers.unassign(CAMP, second.getId())));
        assertNull(second.getAssignment());
    }

    @Test
    void ac18_takingAWorkerOffAPausedJobTakesItOffTheCrew() {
        fixture.site.numbers = new CrewNumbers(2, 4.0, 0.5, Map.of());
        final PlacedStructure hall = fixture.advancing();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        fixture.enlist(hall, first);
        fixture.enlist(hall, second);
        hall.getJob().hold("siege", fixture.now);

        clearInvocations(fixture.constructionSite, fixture.tracker);
        assertEquals("done", reason(fixture.settlers.unassign(CAMP, second.getId())));

        final Job job = hall.getJob();
        assertFalse(job.getStaff().contains(second.getId()), "it leaves the job's staff at once");
        verify(fixture.constructionSite).changed(CAMP);
        verify(fixture.tracker).refresh(fixture.worksite);
        assertEquals(List.of(first), fixture.rule.crew(CAMP, job));
        assertEquals("done", reason(fixture.enlist(hall, fixture.worker())), "its place is free again");

        final PlacedStructure other = fixture.advancing();
        assertEquals("done", reason(fixture.enlist(other, second)));
        assertEquals(List.of(second.getId()), other.getJob().getStaff());
        assertEquals(other.getId().toString(), second.getAssignment());
    }

    @Test
    void ac18_takingAWorkerOffLeavesTheJobPausedWhenTheCrewFallsShort() {
        final PlacedStructure hall = fixture.advancing();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        fixture.enlist(hall, first);
        fixture.enlist(hall, second);
        hall.getJob().hold("siege", fixture.now);
        clearInvocations(fixture.constructionSite, fixture.tracker);

        fixture.settlers.unassign(CAMP, second.getId());
        verify(fixture.constructionSite).changed(CAMP);
        verify(fixture.tracker).refresh(fixture.worksite);
        hall.getJob().release("siege", fixture.now);
        fixture.applyRule(hall);

        assertEquals(List.of(first), fixture.rule.crew(CAMP, hall.getJob()));
        assertTrue(hall.getJob().isHeld(), "1 of 2 Workers left");
    }

    @Test
    void ac18_movingAWorkerToAnotherStructureTakesItOffTheFirstCrew() {
        final PlacedStructure from = fixture.advancing();
        final PlacedStructure to = fixture.advancing();
        final Settler worker = fixture.worker();
        fixture.enlist(from, worker);
        fixture.applyRule(from);
        assertTrue(from.getJob().isHeld());
        clearInvocations(fixture.constructionSite, fixture.tracker);

        assertEquals("done", reason(fixture.settlers.assign(CAMP, worker.getId(), to.getId().toString())));

        assertTrue(from.getJob().getStaff().isEmpty());
        assertEquals(to.getId().toString(), worker.getAssignment());
        verify(fixture.constructionSite).changed(CAMP);
        verify(fixture.tracker).refresh(fixture.worksite);
    }

    @Test
    void ac18_aWorkerTakenOffAJobWhoseTimeIsUpIsLetGoWithItsCrew() {
        final PlacedStructure hall = finishedHall();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        onCrew(hall, first);
        onCrew(hall, second);

        assertEquals("done", reason(fixture.settlers.unassign(CAMP, second.getId())));
        assertEquals(List.of(first.getId(), second.getId()), hall.getJob().getStaff());

        crews.release(CAMP, fixture.holding);

        assertTrue(hall.getJob().getStaff().isEmpty());
    }

    @Test
    void ac18_aStatusChangeFromTakingAWorkerOffLetsAFinishedCrewGo() {
        final PlacedStructure hall = fixture.advancing();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        fixture.enlist(hall, first);
        fixture.enlist(hall, second);
        hall.getJob().hold("siege", fixture.now);
        final PlacedStructure finished = finishedHall();
        final Settler member = fixture.worker();
        onCrew(finished, member);
        doAnswer(invocation -> UtilServer.callEvent(new StructureStatusChangeEvent(CAMP, hall,
                StructureStatus.ADVANCING, StructureStatus.PAUSED)))
                .when(fixture.tracker).refresh(fixture.worksite);

        fixture.settlers.unassign(CAMP, second.getId());

        assertEquals(List.of(first.getId()), hall.getJob().getStaff());
        assertEquals(hall.getId().toString(), first.getAssignment());
        assertNull(member.getAssignment());
    }

    @Test
    void ac19_aMemberThatLeavesTheRosterIsDroppedFromTheStaff() {
        final PlacedStructure hall = fixture.advancing();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        fixture.enlist(hall, first);
        fixture.enlist(hall, second);
        fixture.settlers.remove(CAMP, second.getId());
        final int before = fixture.site.changes;

        crews.release(CAMP, fixture.holding);

        assertEquals(List.of(first.getId()), hall.getJob().getStaff());
        assertTrue(fixture.site.changes > before);
    }

    @Test
    void ac20_aJobWhoseTimeIsUpLetsItsCrewGoOnce() {
        final PlacedStructure hall = finishedHall();
        final Job job = hall.getJob();
        final Settler first = fixture.worker();
        final Settler second = fixture.worker();
        onCrew(hall, first);
        onCrew(hall, second);

        crews.release(CAMP, fixture.holding);
        crews.release(CAMP, fixture.holding);

        assertTrue(job.getStaff().isEmpty());
        assertNull(first.getAssignment());
        assertEquals(SettlerState.IDLE, first.getState());
        assertNull(second.getAssignment());
        assertNotNull(hall.getJob(), "before anyone claims it");
    }

    @Test
    void ac20_aRunningJobKeepsItsCrew() {
        final PlacedStructure hall = fixture.advancing();
        final Settler member = fixture.worker();
        fixture.enlist(hall, member);

        crews.release(CAMP, fixture.holding);

        assertEquals(hall.getId().toString(), member.getAssignment());
        assertEquals(List.of(member.getId()), hall.getJob().getStaff());
    }

    @Test
    void ac21_aCancelledJobLetsItsCrewGo() {
        final PlacedStructure hall = fixture.advancing();
        final Settler member = fixture.worker();
        fixture.enlist(hall, member);
        hall.setJob(null);

        crews.release(CAMP, fixture.holding);

        assertNull(member.getAssignment());
        assertEquals(SettlerState.IDLE, member.getState());
    }

    @Test
    void ac21_aRemovedStructureLetsItsCrewGo() {
        final PlacedStructure hall = fixture.advancing();
        final Settler member = fixture.worker();
        fixture.enlist(hall, member);
        fixture.holding.getStructures().remove(hall);

        crews.release(CAMP, fixture.holding);

        assertNull(member.getAssignment());
    }

    @Test
    void ac22_theSweepLetsGoOfAJobThatFinishedWhileItsWorldWasClosed() {
        final PlacedStructure hall = finishedHall();
        final Settler member = fixture.worker();
        onCrew(hall, member);
        when(fixture.instances.all()).thenReturn(List.of(
                new SiteInstance(UUID.randomUUID(), CAMP, "camp_7", SiteInstance.State.READY)));

        crews.sweep();

        assertNull(member.getAssignment());
    }

    @Test
    void ac22_theSweepUnassignsWorkersWhoseAssignmentPointsAtNoCrew() {
        final PlacedStructure hall = fixture.advancing();
        final Settler offStaff = fixture.worker();
        fixture.settlers.assign(CAMP, offStaff.getId(), hall.getId().toString());
        final Settler nowhere = fixture.worker();
        fixture.settlers.assign(CAMP, nowhere.getId(), UUID.randomUUID().toString());
        final Settler unreadable = fixture.worker();
        fixture.settlers.assign(CAMP, unreadable.getId(), "not-a-structure");
        final Settler farmer = fixture.settler(SettlerKind.RESIDENT);
        farmer.setAssignment("farm");

        crews.release(CAMP, fixture.holding);

        assertNull(offStaff.getAssignment());
        assertNull(nowhere.getAssignment());
        assertNull(unreadable.getAssignment());
        assertNull(farmer.getAssignment(), "a record from when Farmers worked the farm");
    }
}
