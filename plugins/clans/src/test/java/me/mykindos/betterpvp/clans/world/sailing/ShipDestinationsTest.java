package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.site.Placement;
import me.mykindos.betterpvp.core.world.site.Site;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.core.world.site.SiteOwners;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.StringReader;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Where each place on the map leads")
class ShipDestinationsTest {

    private static final String CATALOGUE = """
            veloran:
              display-name: "Veloran"
              world:
                adopt: "veloran"
              lifecycle: PERMANENT
            spawn:
              display-name: "Spawn"
              world:
                adopt: "Spawn"
              lifecycle: PERMANENT
            mining:
              display-name: "Mining Isle"
              world:
                clone: "templates/mining"
              lifecycle: ON_DEMAND
              max: 1
              tiers: [1, 2]
            woodcutting:
              display-name: "Woodcutting Isle"
              world:
                clone: "templates/woodcutting"
              lifecycle: ON_DEMAND
              tiers: [2]
            camp:
              display-name: "Camp"
              world:
                own: "camps/"
              lifecycle: OWNED
            """;

    @Mock
    private SiteInstances instances;

    @Mock
    private CampStore camps;

    @Mock
    private Holding holding;

    @Mock
    private VoyageService voyageService;

    @Mock
    private Placement placement;

    @Mock
    private Player player;

    private SiteRegistry registry;
    private SiteOwners owners;
    private ShipDestinations destinations;

    @BeforeEach
    void setUp() {
        registry = new SiteRegistry(mock(Core.class));
        registry.load(YamlConfiguration.loadConfiguration(new StringReader(CATALOGUE)));
        owners = new SiteOwners();
        destinations = new ShipDestinations(registry, instances, camps, voyageService, placement, owners);

        when(placement.isLocal(any(Site.class))).thenReturn(true);
        when(instances.byWorld(anyString())).thenReturn(Optional.empty());
        when(instances.forKey(any(SiteKey.class))).thenReturn(List.of());
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        standingIn("Somewhere");

        final Camp camp = mock(Camp.class);
        when(camp.getHolding()).thenReturn(holding);
        when(holding.hasBuilt(CampStructures.WATCHTOWER)).thenReturn(true);
        when(camps.cached(7L)).thenReturn(Optional.of(camp));
        owners.register("camp", who -> OptionalLong.of(7L));
    }

    private void standingIn(String worldName) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(worldName);
        when(player.getWorld()).thenReturn(world);
    }

    private Optional<SiteKey> courseTo(MapPlace place) {
        return destinations.courseTo(player, place).map(ShipDestination::getSiteKey);
    }

    @Test
    @DisplayName("Spawn and Veloran lead to their own sites")
    void singleSites() {
        assertEquals(Optional.of(SiteKey.of("spawn")), courseTo(MapPlace.SPAWN));
        assertEquals(Optional.of(SiteKey.of("veloran")), courseTo(MapPlace.VELORAN));
    }

    @Test
    @DisplayName("a camp is sailed to under its owner's key, and by nobody without one")
    void campsBelongToTheirClan() {
        assertEquals(Optional.of(SiteKey.of("camp", 7L)), courseTo(MapPlace.CAMP));

        owners.register("camp", who -> OptionalLong.empty());

        assertEquals(Optional.empty(), courseTo(MapPlace.CAMP));
    }

    @Test
    @DisplayName("setting off has the server of the chosen site get ready")
    void preparesTheChosenSite() {
        destinations.courseTo(player, MapPlace.CAMP).orElseThrow().prepare();

        verify(placement).prepare(SiteKey.of("camp", 7L));
    }

    @Test
    @DisplayName("where you already are is not a course you can set")
    void whereYouAre() {
        standingIn("Spawn");
        when(instances.byWorld("Spawn")).thenReturn(Optional.of(open("spawn")));

        assertEquals(Optional.of(MapPlace.SPAWN), destinations.standingOn(player));
        assertEquals(Optional.empty(), courseTo(MapPlace.SPAWN));
        assertTrue(courseTo(MapPlace.VELORAN).isPresent());
    }

    @Test
    @DisplayName("a place no server can host right now is not a course")
    void unreachablePlaces() {
        when(placement.isLocal(any(Site.class))).thenReturn(false);

        assertEquals(Optional.empty(), courseTo(MapPlace.VELORAN));
        assertEquals(Optional.empty(), courseTo(MapPlace.NEAR));
    }

    @Test
    @DisplayName("AC3: an island no server can host is passed over for one that can be reached")
    void unreachableIslandsAreNotPicked() {
        when(placement.isLocal(registry.get("mining").orElseThrow())).thenReturn(false);

        for (int pick = 0; pick < 50; pick++) {
            assertEquals(Optional.of(SiteKey.of("woodcutting")), courseTo(MapPlace.FAR));
        }
    }

    @Test
    @DisplayName("the Far and Outer Isles are under clouds until the clan's camp has a Watchtower")
    void cloudsNeedAWatchtower() {
        when(holding.hasBuilt(CampStructures.WATCHTOWER)).thenReturn(false);
        assertEquals(Optional.empty(), courseTo(MapPlace.FAR));
        assertTrue(destinations.isClouded(player, MapPlace.OUTER));
        assertFalse(destinations.isClouded(player, MapPlace.NEAR));
        assertTrue(courseTo(MapPlace.NEAR).isPresent());
        assertTrue(destinations.staffCourseTo(player, MapPlace.FAR).isPresent());

        when(holding.hasBuilt(CampStructures.WATCHTOWER)).thenReturn(true);
        assertTrue(courseTo(MapPlace.FAR).isPresent());
        assertFalse(destinations.isClouded(player, MapPlace.OUTER));
    }

    @Test
    @DisplayName("AC3: a tier leads to any island of that tier, and the game picks which")
    void tiersLeadToTheirIslands() {
        final Set<SiteKey> far = new HashSet<>();
        for (int pick = 0; pick < 200; pick++) {
            far.add(courseTo(MapPlace.FAR).orElseThrow());
            assertEquals(Optional.of(SiteKey.of("mining")), courseTo(MapPlace.NEAR));
        }

        assertEquals(Set.of(SiteKey.of("mining"), SiteKey.of("woodcutting")), far);
        assertEquals(Optional.empty(), courseTo(MapPlace.OUTER), "no island is of the third tier");
    }

    @Test
    @DisplayName("AC3: an island that may not open another instance is never picked")
    void fullIslandsAreNotPicked() {
        when(instances.forKey(SiteKey.of("mining"))).thenReturn(List.of(open("mining")));

        assertEquals(Optional.empty(), courseTo(MapPlace.NEAR));
        for (int pick = 0; pick < 50; pick++) {
            assertEquals(Optional.of(SiteKey.of("woodcutting")), courseTo(MapPlace.FAR));
        }
    }

    private static SiteInstance open(String siteId) {
        return new SiteInstance(UUID.randomUUID(), SiteKey.of(siteId), siteId, SiteInstance.State.READY);
    }

    @Test
    @DisplayName("a display name is what the helm shows, whatever the site is called")
    void displayNameIsCarried() {
        final Site mining = registry.get("mining").orElseThrow();
        final ShipDestination course = new ShipDestination(mining, mining.key(), Component.text("Gullwind Cay"),
                voyageService, placement);

        assertEquals("Gullwind Cay", ((TextComponent) course.displayName()).content());
        assertEquals(mining.getTiming(), course.timingFrom(null));
    }
}
