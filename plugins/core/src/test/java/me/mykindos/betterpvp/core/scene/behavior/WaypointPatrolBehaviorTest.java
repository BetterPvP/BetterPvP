package me.mykindos.betterpvp.core.scene.behavior;

import com.destroystokyo.paper.entity.ai.MobGoals;
import dev.brauw.golem.api.Act;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.Wearer;
import me.mykindos.betterpvp.core.models.Clips;
import me.mykindos.betterpvp.core.scene.npc.ModeledNPC;
import me.mykindos.betterpvp.core.scene.npc.NPC;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A patrolling NPC walks its waypoints in order, waits where told, and gives up on legs it can't finish")
class WaypointPatrolBehaviorTest {

    private final World world = mock(World.class);
    private final Mob mob = mock(Mob.class);
    private final NPC npc = mock(NPC.class);
    private final MobGoals goals = mock(MobGoals.class);
    private final Navigator navigator = new Navigator();
    private final Location position = new Location(world, 0, 64, 0);
    private final List<Player> nearby = new ArrayList<>(List.of(mock(Player.class)));
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getMobGoals).thenReturn(goals);
        when(npc.isInitialized()).thenReturn(true);
        when(npc.getEntity()).thenReturn(mob);
        when(mob.isValid()).thenReturn(true);
        when(mob.getWorld()).thenReturn(world);
        when(mob.getLocation()).thenAnswer(invocation -> position.clone());
        when(world.getNearbyPlayers(any(Location.class), anyDouble())).thenAnswer(invocation -> nearby);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("a patrol needs two waypoints, and starting takes over the mob's AI and heads for the first")
    void startingTakesOverTheMob() {
        assertThrows(IllegalArgumentException.class, () -> patrol(PatrolMode.CIRCULAR, at(1, 0)));

        final WaypointPatrolBehavior patrol = patrol(PatrolMode.CIRCULAR, at(10, 0), at(20, 0));
        patrol.start();

        verify(mob).setAI(true);
        verify(goals).removeAllGoals(mob);
        assertEquals(2, navigator.prepared);
        assertEquals(List.of(10), navigator.begun);

        patrol.stop();
        verify(mob).setAI(false);
        assertEquals(1, navigator.stops);
    }

    @Test
    @DisplayName("a model walks and stands with the patrol's clips, and one of its own stays without")
    void modelsGetTheClips() {
        final ShownModel model = mock(ShownModel.class);
        final Wearer wearer = mock(Wearer.class);
        when(wearer.getModels()).thenReturn(List.of(model));
        final ModeledNPC modeled = mock(ModeledNPC.class);
        when(modeled.isInitialized()).thenReturn(true);
        when(modeled.getEntity()).thenReturn(mob);
        when(modeled.getWearer()).thenReturn(wearer);
        final List<Waypoint> route = List.of(new Waypoint(at(10, 0)), new Waypoint(at(20, 0)));

        new WaypointPatrolBehavior(modeled, route, PatrolMode.CIRCULAR, 1.0, "stroll", null).navigator(navigator).start();
        verify(model).setAct(Act.WALK, Clips.loop("stroll", 0.2));
        verify(model, never()).setAct(eq(Act.IDLE), any());

        new WaypointPatrolBehavior(modeled, route, PatrolMode.CIRCULAR, 1.0, null, "rest").navigator(navigator).start();
        verify(model).setAct(Act.IDLE, Clips.loop("rest", 0.2));
    }

    @Test
    @DisplayName("a circular patrol loops back to the start, a backtracking one walks back the way it came")
    void routesLoopOrBacktrack() {
        final WaypointPatrolBehavior circular = patrol(PatrolMode.CIRCULAR, at(10, 0), at(20, 0), at(30, 0));
        circular.start();
        walkTo(circular, 10, 20, 30, 10);
        assertEquals(List.of(10, 20, 30, 10, 20), navigator.begun);

        navigator.begun.clear();
        final WaypointPatrolBehavior backtrack = patrol(PatrolMode.BACKTRACK, at(10, 0), at(20, 0), at(30, 0));
        backtrack.start();
        walkTo(backtrack, 10, 20, 30, 20, 10);
        assertEquals(List.of(10, 20, 30, 20, 10, 20), navigator.begun);
    }

    @Test
    @DisplayName("arriving within a block and a half counts, too far away or too far above doesn't")
    void arrivalHasARadius() {
        final WaypointPatrolBehavior patrol = patrol(PatrolMode.CIRCULAR, at(10, 0), at(20, 0));
        patrol.start();

        position.set(8, 64, 0);
        patrol.tick();
        position.set(10, 68, 0);
        patrol.tick();
        assertEquals(List.of(10), navigator.begun);

        position.set(11, 65, 1);
        patrol.tick();
        assertEquals(List.of(10, 20), navigator.begun);
    }

    @Test
    @DisplayName("a waypoint with a dwell turns the mob to its facing and waits before walking on")
    void dwellingWaits() throws InterruptedException {
        final Location lookout = at(10, 0);
        lookout.setYaw(90);
        final WaypointPatrolBehavior patrol = new WaypointPatrolBehavior(npc,
                List.of(new Waypoint(lookout, 60_000), new Waypoint(at(20, 0))), PatrolMode.CIRCULAR, 1.0, null, null)
                .navigator(navigator);
        patrol.start();

        position.set(10, 64, 0);
        patrol.tick();
        patrol.tick();
        verify(mob).teleport(argThat((Location location) -> location.getYaw() == 90));
        assertEquals(List.of(10), navigator.begun);

        final WaypointPatrolBehavior quick = new WaypointPatrolBehavior(npc,
                List.of(new Waypoint(at(10, 0), 1), new Waypoint(at(20, 0))), PatrolMode.CIRCULAR, 1.0, null, null)
                .navigator(navigator);
        navigator.begun.clear();
        quick.start();
        quick.tick();
        Thread.sleep(5);
        quick.tick();
        assertEquals(List.of(10, 20), navigator.begun);
    }

    @Test
    @DisplayName("a leg the navigator can't continue, or one stuck for five seconds it can't recover, is skipped")
    void unfinishableLegsAreSkipped() {
        final WaypointPatrolBehavior patrol = patrol(PatrolMode.CIRCULAR, at(10, 0), at(20, 0), at(30, 0));
        patrol.start();

        navigator.canAdvance = false;
        patrol.tick();
        assertEquals(List.of(10, 20), navigator.begun);

        navigator.canAdvance = true;
        for (int tick = 0; tick < 99; tick++) {
            patrol.tick();
        }
        assertEquals(0, navigator.recoveries);
        patrol.tick();
        assertEquals(1, navigator.recoveries);
        assertEquals(List.of(10, 20), navigator.begun);

        navigator.canRecover = false;
        for (int tick = 0; tick < 100; tick++) {
            patrol.tick();
        }
        assertEquals(List.of(10, 20, 30), navigator.begun);
    }

    @Test
    @DisplayName("with nobody nearby the patrol stops walking until someone comes back, unless it has no range")
    void nobodyNearbyPauses() {
        final WaypointPatrolBehavior patrol = patrol(PatrolMode.CIRCULAR, at(10, 0), at(20, 0));
        patrol.start();
        nearby.clear();

        position.set(10, 64, 0);
        patrol.tick();
        patrol.tick();
        assertEquals(1, navigator.stops);
        assertEquals(List.of(10), navigator.begun);

        final WaypointPatrolBehavior everywhere = patrol(PatrolMode.CIRCULAR, at(10, 0), at(20, 0))
                .activationRadius(0);
        navigator.begun.clear();
        everywhere.start();
        everywhere.tick();
        assertEquals(List.of(10, 20), navigator.begun);
    }

    @Test
    @DisplayName("a mob that isn't there, or that already had AI, is left alone")
    void aMissingMobIsLeftAlone() {
        final WaypointPatrolBehavior patrol = patrol(PatrolMode.CIRCULAR, at(10, 0), at(20, 0));
        when(mob.isValid()).thenReturn(false);
        patrol.start();
        patrol.tick();
        patrol.stop();
        assertTrue(navigator.begun.isEmpty());

        when(mob.isValid()).thenReturn(true);
        when(mob.hasAI()).thenReturn(true);
        patrol.start();
        patrol.stop();
        verify(mob, never()).setAI(false);
    }

    private void walkTo(WaypointPatrolBehavior patrol, int... xs) {
        for (int x : xs) {
            position.set(x, 64, 0);
            patrol.tick();
        }
    }

    private WaypointPatrolBehavior patrol(PatrolMode mode, Location... route) {
        return new WaypointPatrolBehavior(npc, Waypoint.passingThrough(List.of(route)), mode, 1.0, "walk", "idle")
                .navigator(navigator);
    }

    private Location at(int x, int z) {
        return new Location(world, x, 64, z);
    }

    private static final class Navigator implements PatrolNavigator {
        final List<Integer> begun = new ArrayList<>();
        int prepared;
        int stops;
        int recoveries;
        boolean canAdvance = true;
        boolean canRecover = true;

        @Override
        public void prepare(Mob mob, List<Waypoint> route) {
            prepared = route.size();
        }

        @Override
        public void begin(Mob mob, Location target, double speed) {
            begun.add(target.getBlockX());
        }

        @Override
        public boolean advance(Mob mob, Location target, double speed) {
            return canAdvance;
        }

        @Override
        public boolean recover(Mob mob, Location target, double speed) {
            recoveries++;
            return canRecover;
        }

        @Override
        public void stop(Mob mob) {
            stops++;
        }
    }
}
