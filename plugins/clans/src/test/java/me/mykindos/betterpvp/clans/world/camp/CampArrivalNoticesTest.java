package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureStatus;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerDeparture;
import me.mykindos.betterpvp.core.world.settler.SettlerLeaveReason;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.World;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What a member is told on arriving at their camp: warnings before notices, departures from the last day only, and
 * nothing when nothing waits.
 */
class CampArrivalNoticesTest {

    private static final long NOW = 10_000_000_000L;
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final SiteKey KEY = Camps.keyFor(7);

    private PluginHarness<Clans, ClansComponent> harness;
    private Camps camps;
    private final List<PlacedStructure> structures = new ArrayList<>();
    private final Roster roster = mock(Roster.class);
    private CampArrivalNotices notices;
    private PlayerMock member;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        member = harness.join("Member");
        final World world = member.getWorld();

        camps = mock(Camps.class);
        when(camps.isMember(member, world)).thenReturn(true);
        final Worksite worksite = mock(Worksite.class, RETURNS_DEEP_STUBS);
        when(worksite.getKey()).thenReturn(KEY);
        when(worksite.getHolding().getStructures()).thenReturn(structures);
        final ConstructionSites sites = mock(ConstructionSites.class);
        when(sites.worksite(world)).thenReturn(Optional.of(worksite));
        final StructureStatusTracker tracker = mock(StructureStatusTracker.class);
        when(tracker.now()).thenReturn(NOW);
        final StructureCatalogue catalogue = mock(StructureCatalogue.class);
        when(catalogue.find(anyString())).thenReturn(Optional.empty());
        final SettlerService settlers = mock(SettlerService.class);
        when(settlers.roster(KEY)).thenReturn(Optional.of(roster));
        when(roster.inState(any())).thenReturn(List.of());
        when(roster.getDepartures()).thenReturn(List.of());

        notices = new CampArrivalNotices(harness.getPlugin(), camps, sites, tracker, catalogue, settlers);
        drain();
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void problemsComeBeforeNewsAndOldDeparturesAreLeftOut() {
        structures.add(structure("barracks", StructureStatus.READY_TO_CLAIM));
        structures.add(structure("dock", StructureStatus.NEEDS_REPAIR));
        structures.add(structure("workshop", StructureStatus.DISABLED));
        structures.add(structure("storehouse", StructureStatus.PAUSED));
        structures.add(structure("great_hall", StructureStatus.ACTIVE));
        when(roster.inState(SettlerState.STRIKING)).thenReturn(List.of(mock(Settler.class), mock(Settler.class)));
        when(roster.getDepartures()).thenReturn(List.of(
                new SettlerDeparture("Ada", null, SettlerLeaveReason.UNPAID, NOW - 1000),
                new SettlerDeparture("Bo", null, SettlerLeaveReason.DISMISSED, NOW - 2 * DAY)));

        arrive();

        assertEquals(List.of("clans.camp.notice.needs_repair", "clans.camp.notice.disabled",
                "clans.camp.notice.needs_crew", "clans.camp.notice.striking", "clans.camp.notice.ready",
                "clans.camp.notice.left.unpaid"), keys(drain()));
    }

    @Test
    void nothingIsSaidWhenNothingWaits() {
        structures.add(structure("great_hall", StructureStatus.ACTIVE));

        arrive();

        assertTrue(drain().isEmpty());
    }

    @Test
    void aPlayerArrivingAtSomeoneElsesCampIsToldNothing() {
        structures.add(structure("dock", StructureStatus.NEEDS_REPAIR));
        when(camps.isMember(member, member.getWorld())).thenReturn(false);

        arrive();

        assertTrue(drain().isEmpty());
    }

    @Test
    void joiningAndTheWorldChangeAfterItCountAsOneArrival() {
        structures.add(structure("dock", StructureStatus.NEEDS_REPAIR));

        notices.onJoin(new PlayerJoinEvent(member, Component.empty()));
        notices.onChangedWorld(new PlayerChangedWorldEvent(member, member.getWorld()));
        harness.getServer().getScheduler().performTicks(40);

        assertEquals(List.of("clans.camp.notice.needs_repair"), keys(drain()));
    }

    private void arrive() {
        notices.onJoin(new PlayerJoinEvent(member, Component.empty()));
        harness.getServer().getScheduler().performTicks(40);
    }

    private List<Component> drain() {
        final List<Component> lines = new ArrayList<>();
        Component next;
        while ((next = member.nextComponentMessage()) != null) {
            lines.add(next);
        }
        return lines;
    }

    /** The translation keys of the lines, skipping the blank lines around them. */
    private static List<String> keys(List<Component> lines) {
        final List<String> keys = new ArrayList<>();
        lines.forEach(line -> findKey(line).ifPresent(keys::add));
        return keys;
    }

    private static Optional<String> findKey(Component component) {
        if (component instanceof TranslatableComponent translatable
                && translatable.key().startsWith("clans.camp.notice.")) {
            return Optional.of(translatable.key());
        }
        return component.children().stream().map(CampArrivalNoticesTest::findKey).flatMap(Optional::stream)
                .findFirst();
    }

    private static PlacedStructure structure(String type, StructureStatus status) {
        final PlacedStructure structure = mock(PlacedStructure.class);
        when(structure.getType()).thenReturn(type);
        when(structure.status(NOW)).thenReturn(status);
        return structure;
    }

}
