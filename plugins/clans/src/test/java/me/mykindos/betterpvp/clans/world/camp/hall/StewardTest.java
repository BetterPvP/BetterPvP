package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.CampConstruction;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureShapes;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Steward stands on the Great Hall's steward point, or above the hall where its build has none, follows the hall
 * when it moves, and is not there while the hall isn't standing.
 */
class StewardTest {

    private static final SiteKey CAMP = Camps.keyFor(7);

    private PluginHarness<Clans, ClansComponent> harness;
    private final ConstructionSites sites = mock(ConstructionSites.class);
    private final StructureShapes shapes = mock(StructureShapes.class);
    private final WorldContentScope scope = mock(WorldContentScope.class);
    private final Holding holding = new Holding();
    private Steward steward;
    private World world;
    private PlacedStructure hall;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        world = harness.getServer().addSimpleWorld("camp-7");
        steward = MenuProbe.build(Steward.class, sites, shapes);
        hall = new PlacedStructure(UUID.randomUUID(), CampConstruction.GREAT_HALL, new StructurePosition(10, 64, 20, 0),
                StructureCondition.ACTIVE);
        holding.getStructures().add(hall);
        when(sites.worksite(world)).thenReturn(Optional.of(
                new Worksite(CAMP, mock(ConstructionSite.class), holding, world)));
        when(shapes.point(eq(world), eq(hall), eq(Steward.POINT))).thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theStewardStandsAboveTheHallWhenItsBuildHasNoPoint() {
        install();

        assertEquals(new Location(world, 10.5, 65, 20.5), spawned().getAnchor().clone());
    }

    @Test
    void theStewardStandsOnTheHallsStewardPoint() {
        final Location point = new Location(world, 14.3, 66, 22.8, 90, 30);
        when(shapes.point(eq(world), eq(hall), eq(Steward.POINT))).thenReturn(Optional.of(point));

        install();

        final Location at = spawned().getAnchor();
        assertEquals(14.5, at.getX());
        assertEquals(22.5, at.getZ());
        assertEquals(90, at.getYaw());
        assertEquals(0, at.getPitch(), "Looking straight ahead");
    }

    @Test
    void thereIsNoStewardWhileTheHallIsNotStanding() {
        hall.setCondition(StructureCondition.UNDER_CONSTRUCTION);

        install();

        verify(scope, never()).add(any(SceneSpawn.class));
    }

    @Test
    void theStewardFollowsTheHallWhenItMovesAndStaysPutOtherwise() {
        install();
        steward.tick();
        verify(scope, times(1)).add(any(SceneSpawn.class));

        hall.setPosition(new StructurePosition(30, 64, 40, 0));
        steward.tick();

        final ArgumentCaptor<SceneSpawn> spawns = ArgumentCaptor.forClass(SceneSpawn.class);
        verify(scope, times(2)).add(spawns.capture());
        assertEquals(30, spawns.getValue().getAnchor().getBlockX());
    }

    private void install() {
        steward.content().install(world, mock(RegionIndex.class), scope);
    }

    private SceneSpawn spawned() {
        final ArgumentCaptor<SceneSpawn> spawn = ArgumentCaptor.forClass(SceneSpawn.class);
        verify(scope).add(spawn.capture());
        return spawn.getValue();
    }

}
