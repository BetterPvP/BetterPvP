package me.mykindos.betterpvp.clans.world.camp.upgrade;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.ConstructionSites;
import me.mykindos.betterpvp.core.world.construction.FitCheck;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureCatalogue;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureStatusTracker;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.schematic.SchematicService;
import me.mykindos.betterpvp.core.world.schematic.ghost.GhostPreview;
import me.mykindos.betterpvp.core.world.schematic.ghost.GhostPreviews;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import me.mykindos.betterpvp.structure.Schematic;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Surveyor's Table shows a member the next stage of a structure where it stands, says whether it fits, and puts
 * the ghost away once its time is up.
 */
class SurveyorsTableTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final long NOW = 1_000_000L;

    private PluginHarness<Clans, ClansComponent> harness;
    private final CampUpgrades upgrades = mock(CampUpgrades.class);
    private final CampStore store = mock(CampStore.class);
    private final ConstructionSites sites = mock(ConstructionSites.class);
    private final StructureStatusTracker tracker = mock(StructureStatusTracker.class);
    private final SchematicService schematics = mock(SchematicService.class);
    private final FitCheck fitCheck = mock(FitCheck.class);
    private final GhostPreviews previews = mock(GhostPreviews.class);
    private final GhostPreview preview = mock(GhostPreview.class);
    private final Camp camp = new Camp();
    private SurveyorsTable table;
    private PlayerMock member;
    private PlacedStructure workshop;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        member = harness.join("Member");
        final CampConfig config = MenuProbe.build(CampConfig.class, harness.getPlugin());
        final StructureCatalogue catalogue = new StructureCatalogue();
        MenuProbe.build(CampStructures.class, config, catalogue, upgrades);
        table = MenuProbe.buildExactly(SurveyorsTable.class, upgrades, config, store, sites, tracker, catalogue,
                schematics, fitCheck, previews);
        workshop = new PlacedStructure(UUID.randomUUID(), CampStructures.WORKSHOP, new StructurePosition(0, 64, 0, 0),
                StructureCondition.ACTIVE);
        camp.getHolding().getStructures().add(workshop);
        when(store.cached(7)).thenReturn(Optional.of(camp));
        when(upgrades.has(CAMP, CampStructures.WORKSHOP, SurveyorsTable.ID)).thenReturn(true);
        when(sites.worksite(member.getWorld())).thenReturn(Optional.of(
                new Worksite(CAMP, mock(ConstructionSite.class), camp.getHolding(), member.getWorld())));
        when(tracker.now()).thenReturn(NOW);
        when(schematics.load(anyString())).thenReturn(Optional.of(mock(Schematic.class)));
        when(previews.open(any(), any())).thenReturn(preview);
        when(fitCheck.clashes(any(), any(), any(), any(), any())).thenReturn(new LongOpenHashSet());
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void onlyStandingStructuresWithANextStageCanBeSurveyed() {
        final PlacedStructure unplaced = new PlacedStructure(UUID.randomUUID(), CampStructures.BARRACKS,
                new StructurePosition(0, 64, 0, 0), StructureCondition.NOT_PLACED);
        final PlacedStructure topped = new PlacedStructure(UUID.randomUUID(), CampStructures.BARRACKS,
                new StructurePosition(0, 64, 0, 0), StructureCondition.ACTIVE);
        topped.setStage(2);
        camp.getHolding().getStructures().add(unplaced);
        camp.getHolding().getStructures().add(topped);

        assertEquals(List.of(workshop), table.surveyable(CAMP));
    }

    @Test
    void aStructureThatFitsShowsItsGhostAndSaysForHowLong() {
        assertTrue(table.survey(member, CAMP, workshop.getId()));

        verify(preview).show(any(), any(Integer.class));
        assertEquals(List.of("clans.camp.upgrade.surveyors_table.fits"), keys());
        assertEquals(30, table.seconds(), "The default when camps.yml sets no time");
    }

    @Test
    void aClashSaysWhatItRunsInto() {
        final LongOpenHashSet clashes = new LongOpenHashSet();
        clashes.add(42L);
        when(fitCheck.clashes(any(), any(), any(), any(), any())).thenReturn(clashes);
        when(fitCheck.problem(any(), any(), any(), any(), any())).thenReturn(Optional.empty());

        assertTrue(table.survey(member, CAMP, workshop.getId()));

        assertTrue(keys().contains("clans.camp.upgrade.surveyors_table.clashes"));
    }

    @Test
    void theGhostIsPutAwayOnceItsTimeIsUp() {
        table.survey(member, CAMP, workshop.getId());
        when(previews.of(member)).thenReturn(Optional.of(preview));

        table.expire();
        verify(previews, never()).close(member);

        when(tracker.now()).thenReturn(NOW + 31_000);
        table.expire();
        verify(previews).close(member);
    }

    @Test
    void aSurveyIsRefusedWithItsReason() {
        assertFalse(table.survey(member, CAMP, UUID.randomUUID()));
        assertEquals(List.of("core.construction.missing_structure"), keys());

        workshop.setStage(10);
        assertFalse(table.survey(member, CAMP, workshop.getId()));
        assertEquals(List.of("core.construction.max_stage"), keys());

        workshop.setStage(0);
        when(schematics.load(anyString())).thenReturn(Optional.empty());
        assertFalse(table.survey(member, CAMP, workshop.getId()));
        assertEquals(List.of("core.construction.no_build"), keys());

        when(sites.worksite(member.getWorld())).thenReturn(Optional.empty());
        assertFalse(table.survey(member, CAMP, workshop.getId()));
        assertEquals(List.of("clans.camp.menu.structures.not_in_camp"), keys());

        when(upgrades.has(CAMP, CampStructures.WORKSHOP, SurveyorsTable.ID)).thenReturn(false);
        assertFalse(table.survey(member, CAMP, workshop.getId()));
        assertEquals(List.of("clans.camp.upgrade.surveyors_table.inactive"), keys());
        table.open(member, CAMP, null);
        assertEquals(List.of("clans.camp.upgrade.surveyors_table.inactive"), keys());
    }

    /** The translation keys at the top of each message the member got since last asked. */
    private List<String> keys() {
        final List<String> keys = new ArrayList<>();
        Component next;
        while ((next = member.nextComponentMessage()) != null) {
            findKey(next).ifPresent(keys::add);
        }
        return keys;
    }

    private static Optional<String> findKey(Component component) {
        if (component instanceof TranslatableComponent translatable) {
            return Optional.of(translatable.key());
        }
        return component.children().stream().map(SurveyorsTableTest::findKey).flatMap(Optional::stream).findFirst();
    }

}
