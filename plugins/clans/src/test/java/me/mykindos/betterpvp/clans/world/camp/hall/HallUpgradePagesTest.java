package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.ProsperityFactors;
import me.mykindos.betterpvp.clans.world.camp.structure.CampConstruction;
import me.mykindos.betterpvp.clans.world.camp.upgrade.GreatBell;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.construction.PlacedStructure;
import me.mykindos.betterpvp.core.world.construction.StructureCondition;
import me.mykindos.betterpvp.core.world.construction.StructurePosition;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.UUID;

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreText;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.opened;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The pages of the Great Hall's upgrades that are about settlers: the Great bell and the Prosperity breakdown. */
class HallUpgradePagesTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final int STATUS = 4;
    private static final int RING = 13;

    private PluginHarness<Clans, ClansComponent> harness;
    private PlayerMock viewer;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Leader");
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void ringingTheBellShowsItsCooldownAndARefusalItsReason() {
        final HallMenus menus = mock(HallMenus.class);
        final GreatBell bell = mock(GreatBell.class);
        final PlacedStructure hall = new PlacedStructure(UUID.randomUUID(), CampConstruction.GREAT_HALL,
                new StructurePosition(0, 64, 0, 0), StructureCondition.ACTIVE);
        final GreatBellMenu ready = new GreatBellMenu(menus, bell, CAMP, hall, null);
        assertTrue(loreMentions(view(ready, STATUS).orElseThrow(), "clans.camp.upgrade.great_bell.ready"));

        when(bell.readyIn(CAMP)).thenReturn(60_000L);
        click(ready, RING, viewer, ClickType.LEFT);
        verify(bell).ring(viewer, CAMP, hall);
        verify(menus, never()).refuse(any(), anyString());
        assertTrue(loreMentions(view(opened(viewer), STATUS).orElseThrow(), "clans.camp.upgrade.great_bell.cooldown"));
        assertEquals(Material.GRAY_DYE, view(opened(viewer), RING).orElseThrow().getMaterial());

        when(bell.ring(viewer, CAMP, hall)).thenReturn("clans.camp.upgrade.great_bell.cooldown");
        click(opened(viewer), RING, viewer, ClickType.LEFT);
        verify(menus).refuse(viewer, "clans.camp.upgrade.great_bell.cooldown");
    }

    @Test
    void theProsperityBreakdownShowsWhatEachRarityAdds() {
        final ProsperityBreakdownMenu menu = new ProsperityBreakdownMenu(new ProsperityFactors(List.of(
                new ProsperityFactors.Factor(SettlerRarity.COMMON, 2, 20),
                new ProsperityFactors.Factor(SettlerRarity.LEGENDARY, 1, 80)), 100), null);

        assertTrue(loreText(view(menu, STATUS).orElseThrow()).contains("100"));
        final ItemView common = view(menu, 21).orElseThrow();
        assertTrue(mentions(common.getDisplayName(), "core.settler.rarity.common"));
        assertTrue(text(common.getDisplayName()).contains("2"));
        assertTrue(loreText(common).contains("+20"));
        assertTrue(loreText(view(menu, 22).orElseThrow()).contains("+80"));

        final ProsperityBreakdownMenu empty = new ProsperityBreakdownMenu(new ProsperityFactors(List.of(), 0), null);
        assertTrue(loreMentions(view(empty, STATUS).orElseThrow(), "clans.camp.upgrade.prosperity_breakdown.empty"));
    }
}
