package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.upgrade.FeastTable;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Feast Table's page: whether a feast is laid, what each food is worth, and laying one.
 */
class FeastTableMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final int STATUS = 4;
    private static final int VALUES = 11;
    private static final int LAY = 15;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final FeastTable feast = mock(FeastTable.class);
    private PlayerMock viewer;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Cook");
        final Map<String, Integer> values = new LinkedHashMap<>();
        values.put("minecraft:bread", 2);
        values.put("not_a_food", 1);
        when(feast.values()).thenReturn(values);
        when(feast.length()).thenReturn(Duration.ofHours(2));
        when(feast.cost()).thenReturn(64);
        when(feast.bonus()).thenReturn(5);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theStatusSaysWhetherAFeastIsLaid() {
        assertTrue(loreMentions(view(open(), STATUS).orElseThrow(), "clans.camp.upgrade.feast_table.none"));

        when(feast.timeLeft(CAMP)).thenReturn(600_000L);
        assertTrue(loreMentions(view(open(), STATUS).orElseThrow(), "clans.camp.upgrade.feast_table.laid_for"));
    }

    @Test
    void eachFoodsWorthIsListedEvenOneTheGameDoesNotKnow() {
        assertEquals(2, view(open(), VALUES).orElseThrow().getLore().size());
    }

    @Test
    void layingAFeastIsConfirmedOrRefusedWithItsReason() {
        click(open(), LAY, viewer, ClickType.LEFT);
        verify(feast).lay(viewer, CAMP);
        verify(menus).confirm(eq(viewer), eq("clans.camp.upgrade.feast_table.laid"), any(), any());

        when(feast.lay(viewer, CAMP)).thenReturn("clans.camp.upgrade.feast_table.not_enough");
        click(open(), LAY, viewer, ClickType.LEFT);
        verify(menus).refuse(viewer, "clans.camp.upgrade.feast_table.not_enough");
    }

    @Test
    void theLayButtonSaysWhatTheMemberCarries() {
        when(feast.carried(viewer)).thenReturn(30);

        assertTrue(loreMentions(view(open(), LAY).orElseThrow(), "clans.camp.upgrade.feast_table.carried"));
    }

    private FeastTableMenu open() {
        return new FeastTableMenu(menus, feast, viewer, CAMP, null);
    }

}
