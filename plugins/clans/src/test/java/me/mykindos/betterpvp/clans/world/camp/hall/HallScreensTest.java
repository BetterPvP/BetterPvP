package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampConfig;
import me.mykindos.betterpvp.clans.world.camp.CampConstruction;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.resource.CampResources;
import me.mykindos.betterpvp.clans.world.camp.settler.CampSettlers;
import me.mykindos.betterpvp.clans.world.camp.settler.SettlerConfig;
import me.mykindos.betterpvp.clans.world.camp.settler.ShippedSettlers;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructure;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.ScreenState;
import me.mykindos.betterpvp.core.world.construction.ConstructionChecks;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureFlags;
import me.mykindos.betterpvp.core.world.construction.StructureStage;
import me.mykindos.betterpvp.core.world.construction.blueprint.BlueprintSessions;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** What the Great Hall's pages show, and which page follows which click. */
class HallScreensTest {

    private static final SiteKey CAMP = Camps.keyFor(7);

    private final GuiScreens gui = mock(GuiScreens.class);
    private final CampStore store = mock(CampStore.class);
    private final CampResources resources = mock(CampResources.class);
    private final CampStructures structures = mock(CampStructures.class);
    private final ConstructionChecks checks = mock(ConstructionChecks.class);
    private final BlueprintSessions blueprints = mock(BlueprintSessions.class);
    private final CampSettlers settlers = mock(CampSettlers.class);
    private final Camp camp = new Camp();
    private final Roster roster = new Roster();
    private PluginHarness<Clans, ClansComponent> harness;
    private Player player;
    private HallScreens screens;

    private String page;
    private ScreenState state;
    private Map<String, ActionHandler> bindings;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        player = harness.join("Leader");
        final SettlerConfig config = ShippedSettlers.config();
        final CampConfig campConfig = mock(CampConfig.class);
        when(campConfig.getChestCapacity()).thenReturn(250);
        when(store.cached(7)).thenReturn(Optional.of(camp));
        when(settlers.roster(CAMP)).thenReturn(Optional.of(roster));
        when(settlers.populationCap(CAMP)).thenReturn(6);
        when(settlers.look(eq(CAMP), any())).thenReturn(config.defaultLook());
        when(checks.unavailable(any(), any(), any())).thenReturn(Optional.empty());
        final List<CampStructure> all = List.of(
                structure(CampConstruction.GREAT_HALL, 3, false),
                structure(CampStructures.WORKSHOP, 1, true),
                structure(CampStructures.STOREHOUSE, 1, true),
                structure(CampStructures.FORGE, 1, true));
        when(structures.all()).thenReturn(all);
        doAnswer(call -> {
            page = call.getArgument(1);
            state = new ScreenState(call.getArgument(2));
            bindings = call.getArgument(3);
            return null;
        }).when(gui).open(any(Player.class), anyString(), anyMap(), anyMap());
        screens = new HallScreens(gui, new HallPages(store, resources, campConfig, structures, checks, settlers, config),
                structures, checks, blueprints);
        screens.openStart(player, CAMP);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theStewardOpensTheStartPageForMembersAndTheInventoryHubForThoseWhoSneak() {
        final Clan clan = mock(Clan.class);
        final ClanManager clans = mock(ClanManager.class);
        when(clans.getClanById(7L)).thenReturn(Optional.of(clan));
        when(clan.getMemberByUUID(any(UUID.class))).thenReturn(Optional.empty());
        final HallMenus menus = MenuProbe.build(HallMenus.class, clans, screens);
        page = null;

        menus.openHub(player, CAMP);
        assertNull(page, "not a member");

        when(clan.getMemberByUUID(player.getUniqueId())).thenReturn(Optional.of(mock(ClanMember.class)));
        menus.openHub(player, CAMP);
        assertEquals("clans:hall_start", page);

        page = null;
        player.setSneaking(true);
        menus.openHub(player, CAMP);
        assertNull(page);
        assertInstanceOf(GreatHallMenu.class, MenuProbe.opened(player));
    }

    @Test
    void theStartPageLeadsToEveryPageAndEachLeadsBack() {
        for (String target : List.of("resources", "build", "settlers")) {
            click(target);
            assertEquals("clans:hall_" + target, page);
            click("start");
            assertEquals("clans:hall_start", page);
        }
    }

    @Test
    void resourcesShowWhatTheCampHoldsAndWhenItsStorageIsFull() {
        camp.getResources().put("wood", 210);
        when(resources.total(camp)).thenReturn(210);
        when(resources.capacity(camp)).thenReturn(500);
        click("resources");
        assertEquals(210, state.get("wood"));
        assertEquals(0, state.get("iron"));
        assertEquals(false, state.get("full"));

        when(resources.total(camp)).thenReturn(500);
        click("resources");
        assertEquals(true, state.get("full"));
    }

    @Test
    void aCostTheCampCannotPayIsMarkedShort() {
        camp.getResources().put("wood", 150);
        camp.getResources().put("stone", 99);
        click("build");

        final List<Map<String, Object>> costs = entries(entries("structures").getFirst().get("costs"));
        assertEquals(List.of("hall/wood_small", "hall/stone_small"), costs.stream().map(cost -> cost.get("icon")).toList());
        assertEquals(List.of(false, true), costs.stream().map(cost -> cost.get("short")).toList());
    }

    @Test
    void buildingHandsOverTheBlueprintAndClosesTheMenu() {
        when(blueprints.blueprintFor(any())).thenReturn(new ItemStack(Material.PAPER));
        click("build");
        final ActionResult result = click("blueprint", Map.of("structure", CampStructures.WORKSHOP));

        assertTrue(player.getInventory().contains(Material.PAPER));
        assertEquals(ActionResult.Kind.CLOSE, result.getKind());
    }

    @Test
    void aStructureTheCampCanNoLongerBuildGivesNothingAndShowsWhy() {
        click("build");
        assertEquals(true, entries("structures").getFirst().get("ready"));

        when(checks.unavailable(any(), any(), any())).thenReturn(Optional.of(Component.text("Not enough wood")));
        click("blueprint", Map.of("structure", CampStructures.WORKSHOP));

        assertFalse(player.getInventory().contains(Material.PAPER));
        assertEquals("clans:hall_build", page);
        assertEquals(false, entries("structures").getFirst().get("ready"));
        assertTrue(plain(entries("structures").getFirst().get("tip")).contains("Not enough wood"));
    }

    @Test
    void theBuildPageTurnsThroughWhatAClanBuildsItself() {
        click("build");
        assertEquals(List.of(CampStructures.WORKSHOP, CampStructures.STOREHOUSE), shownStructures());
        assertEquals(2, state.get("pages"));

        click("next_structures");
        assertEquals("clans:hall_build", page);
        assertEquals(List.of(CampStructures.FORGE), shownStructures());
        click("next_structures");
        assertEquals(2, state.get("page"));

        when(checks.unavailable(any(), any(), any())).thenReturn(Optional.of(Component.text("Not enough wood")));
        click("blueprint", Map.of("structure", CampStructures.FORGE));
        assertEquals(List.of(CampStructures.FORGE), shownStructures(), "a refusal stays on the page it came from");

        click("previous_structures");
        assertEquals(1, state.get("page"));
    }

    @Test
    void aThirdCostGoesBesideTheTime() {
        final StructureStage stage = structures.find(CampStructures.FORGE).orElseThrow().stage(0);
        when(stage.getCost()).thenReturn(ResourceCost.of(Map.of("wood", 1, "stone", 2, "iron", 3)));
        click("build");
        assertEquals(List.of(), entries("structures").getFirst().get("more_costs"));

        click("next_structures");
        final Map<String, Object> forge = entries("structures").getFirst();
        assertEquals(List.of("hall/wood_small", "hall/stone_small"),
                entries(forge.get("costs")).stream().map(cost -> cost.get("icon")).toList());
        assertEquals(List.of("hall/iron_small"),
                entries(forge.get("more_costs")).stream().map(cost -> cost.get("icon")).toList());
    }

    @Test
    void onlyTheStorehouseSaysHowMuchItStores() {
        click("build");
        assertTrue(plain(entries("structures").getLast().get("tip")).contains("250"));
        click("next_structures");
        assertFalse(plain(entries("structures").getFirst().get("tip")).contains("250"));
    }

    @Test
    void settlersComeFirstThenRoomForMoreThenWhatTheNextStageOpens() {
        settler("Aldric Tanner", SettlerRarity.RARE, SettlerKind.WORKER);
        click("settlers");

        final List<Map<String, Object>> places = places();
        assertEquals(List.of("settler", "empty", "empty", "empty", "empty", "empty", "locked", "locked"),
                places.stream().map(place -> place.get("kind")).toList());
        assertEquals(Component.text("Aldric", SettlerRarity.RARE.getColor()), places.getFirst().get("name"));
        assertEquals("modelengine:entity/models/farmer", places.getFirst().get("skin"));
        final String tip = plain(places.getFirst().get("tip"));
        assertTrue(tip.contains("Aldric Tanner") && tip.contains("1.6"), tip);
        assertTrue(plain(places.getLast().get("tip")).contains("Hall stage 2"), plain(places.getLast().get("tip")));
        assertEquals(2, state.get("pages"));
    }

    @Test
    void thePagerTurnsWithinThePlacesThereAre() {
        click("settlers");
        click("next");
        assertEquals(2, state.get("page"));
        assertEquals(4, places().size(), "12 places, 8 on the first page");
        click("next");
        assertEquals(2, state.get("page"));
        click("previous");
        assertEquals(1, state.get("page"));
    }

    @Test
    void theLastGreatHallStageLeavesNothingLocked() {
        when(settlers.populationCap(CAMP)).thenReturn(20);
        click("settlers");
        click("next");
        click("next");
        assertEquals(4, places().size());
        assertTrue(places().stream().allMatch(place -> place.get("kind").equals("empty")));
    }

    private List<Object> shownStructures() {
        return entries("structures").stream().map(structure -> structure.get("id")).toList();
    }

    private CampStructure structure(String id, int stages, boolean demolishable) {
        final CampStructure structure = mock(CampStructure.class);
        final StructureStage stage = mock(StructureStage.class);
        when(stage.getCost()).thenReturn(ResourceCost.of(Map.of("wood", 150, "stone", 100)));
        when(stage.getBuildTime()).thenReturn(Duration.ofMinutes(20));
        when(stage.getWorkers()).thenReturn(1);
        when(structure.getId()).thenReturn(id);
        when(structure.getDisplayName()).thenReturn(Component.text(id));
        when(structure.getDescription()).thenReturn(Component.text("What it does"));
        when(structure.stage(0)).thenReturn(stage);
        when(structure.getStages()).thenReturn(Stream.generate(() -> stage).limit(stages).toList());
        when(structure.stageName(1)).thenReturn(Component.text("Hall stage 2"));
        when(structure.getFlags()).thenReturn(StructureFlags.builder().demolishable(demolishable).build());
        when(structures.find(id)).thenReturn(Optional.of(structure));
        return structure;
    }

    private void settler(String name, SettlerRarity rarity, SettlerKind kind) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName(name);
        settler.setRarity(rarity);
        settler.setKind(kind);
        roster.getSettlers().add(settler);
    }

    private ActionResult click(String action) {
        return click(action, Map.of());
    }

    private ActionResult click(String action, Map<String, Object> args) {
        return bindings.get(action).handle(new ActionHandler.Context(player, state, args));
    }

    private List<Map<String, Object>> places() {
        return Stream.concat(entries("row1").stream(), entries("row2").stream()).toList();
    }

    private List<Map<String, Object>> entries(String key) {
        return entries(state.get(key));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> entries(Object list) {
        return (List<Map<String, Object>>) list;
    }

    private static String plain(Object component) {
        return PlainTextComponentSerializer.plainText().serialize((Component) component);
    }
}
