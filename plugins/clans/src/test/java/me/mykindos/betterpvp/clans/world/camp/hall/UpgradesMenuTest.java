package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camp;
import me.mykindos.betterpvp.clans.world.camp.CampStore;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructure;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.ResourceCost;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.construction.StructureUpgrade;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The structures that offer upgrades, and how many picks each still has waiting. */
class UpgradesMenuTest {

    private static final long CLAN = 7;
    private static final SiteKey CAMP = Camps.keyFor(CLAN);
    private static final int FIRST = 10;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final Camp camp = new Camp();
    private PlayerMock viewer;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Leader");
        final CampStore store = mock(CampStore.class);
        when(store.cached(CLAN)).thenReturn(Optional.of(camp));
        final CampStructure workshop = type(List.of(upgrade("rush_order", 0), upgrade("job_board", 1)));
        final CampStructure plain = type(List.of());
        final CampStructures structures = mock(CampStructures.class);
        when(structures.find(CampStructures.WORKSHOP)).thenReturn(Optional.of(workshop));
        when(structures.find(CampStructures.STOREHOUSE)).thenReturn(Optional.of(plain));
        when(menus.getStore()).thenReturn(store);
        when(menus.getStructures()).thenReturn(structures);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aStructureShowsHowManyPicksWait() {
        final PlacedStructure workshop = place(CampStructures.WORKSHOP, StructureCondition.ACTIVE);
        workshop.setStage(1);
        workshop.getUpgrades().put(0, "rush_order");

        final ItemView waiting = view(open(), FIRST).orElseThrow();
        assertEquals("Workshop", text(waiting.getDisplayName()));
        assertTrue(loreMentions(waiting, "clans.camp.upgrade.menu.waiting"));

        workshop.getUpgrades().put(1, "job_board");
        assertFalse(loreMentions(view(open(), FIRST).orElseThrow(), "clans.camp.upgrade.menu.waiting"));
    }

    @Test
    void structuresWithNothingToOfferOrNotStandingAreLeftOut() {
        place(CampStructures.STOREHOUSE, StructureCondition.ACTIVE);
        place(CampStructures.WORKSHOP, StructureCondition.UNDER_CONSTRUCTION);

        final UpgradesMenu menu = open();

        assertTrue(view(menu, FIRST).isEmpty());
        assertTrue(mentions(view(menu, 13).orElseThrow().getDisplayName(), "clans.camp.upgrade.menu.none"));
    }

    private UpgradesMenu open() {
        return new UpgradesMenu(menus, viewer, CAMP, null);
    }

    private PlacedStructure place(String type, StructureCondition condition) {
        final PlacedStructure structure = new PlacedStructure(UUID.randomUUID(), type,
                new StructurePosition(0, 64, 0, 0), condition);
        camp.getHolding().getStructures().add(structure);
        return structure;
    }

    private static CampStructure type(List<StructureUpgrade> upgrades) {
        final CampStructure type = mock(CampStructure.class);
        when(type.getUpgrades()).thenReturn(upgrades);
        when(type.getIcon()).thenReturn(Material.CRAFTING_TABLE);
        when(type.getDisplayName()).thenReturn(Component.text("Workshop"));
        when(type.stageName(anyInt())).thenReturn(Component.text("Workshop"));
        when(type.pickedAt(any(), anyInt())).thenCallRealMethod();
        when(type.upgrade(any())).thenCallRealMethod();
        return type;
    }

    private static StructureUpgrade upgrade(String id, int stage) {
        return new StructureUpgrade(id, stage, ResourceCost.NONE, Duration.ZERO, null);
    }
}
