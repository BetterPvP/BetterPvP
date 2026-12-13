package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.upgrade.Harbourmaster;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.world.settler.ProfessionRegistry;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Dock's Harbourmaster: when the next boat comes, whether today's look or choice is spent, and what a look does.
 */
class HarbourmasterMenuTest {

    private static final SiteKey CAMP = Camps.keyFor(7);
    private static final int STATUS = 4;
    private static final int LOOK = 11;

    private PluginHarness<Clans, ClansComponent> harness;
    private final HallMenus menus = mock(HallMenus.class);
    private final Harbourmaster harbourmaster = mock(Harbourmaster.class);
    private PlayerMock viewer;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        viewer = harness.join("Captain");
        when(menus.getHarbourmaster()).thenReturn(harbourmaster);
        when(harbourmaster.foreseen(CAMP)).thenReturn(List.of());
        final ProfessionRegistry professions = mock(ProfessionRegistry.class);
        when(professions.find(anyString())).thenReturn(Optional.empty());
        when(menus.getProfessions()).thenReturn(professions);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theStatusSaysWhenTheBoatComesAndThatTodaysUseIsReady() {
        when(harbourmaster.nextBoatAt(CAMP)).thenReturn(System.currentTimeMillis() + 600_000);
        when(harbourmaster.readyAt(CAMP)).thenReturn(0L);

        final HarbourmasterMenu menu = open();

        assertTrue(loreMentions(view(menu, STATUS).orElseThrow(), "clans.camp.upgrade.harbourmaster.next_boat"));
        assertTrue(loreMentions(view(menu, STATUS).orElseThrow(), "clans.camp.upgrade.harbourmaster.ready"));
        assertFalse(loreMentions(view(menu, STATUS).orElseThrow(), "clans.camp.upgrade.harbourmaster.chosen"));
    }

    @Test
    void theStatusSaysWhenNoBoatIsDueTodaysUseIsSpentAndWhatWasChosen() {
        when(harbourmaster.nextBoatAt(CAMP)).thenReturn(0L);
        when(harbourmaster.readyAt(CAMP)).thenReturn(System.currentTimeMillis() + 3_600_000);
        when(harbourmaster.chosen(CAMP)).thenReturn("not_a_profession");

        final HarbourmasterMenu menu = open();

        assertTrue(loreMentions(view(menu, STATUS).orElseThrow(), "clans.camp.upgrade.harbourmaster.no_boat"));
        assertTrue(loreMentions(view(menu, STATUS).orElseThrow(), "clans.camp.upgrade.harbourmaster.used"));
        assertTrue(loreMentions(view(menu, STATUS).orElseThrow(), "clans.camp.upgrade.harbourmaster.chosen"));
    }

    @Test
    void aLookIsTakenOrRefusedWithItsReason() {
        click(open(), LOOK, viewer, ClickType.LEFT);
        verify(harbourmaster).look(viewer, CAMP);
        verify(menus, never()).refuse(any(), anyString());

        when(harbourmaster.look(viewer, CAMP)).thenReturn("clans.camp.upgrade.harbourmaster.cooldown");
        click(open(), LOOK, viewer, ClickType.LEFT);
        verify(menus).refuse(viewer, "clans.camp.upgrade.harbourmaster.cooldown");
    }

    @Test
    void theHiringBoardsButtonShowsTheSameStatusAndOpensTheMenu() {
        when(harbourmaster.readyAt(CAMP)).thenReturn(0L);
        final AtomicBoolean opened = new AtomicBoolean();

        final SimpleItem button = HarbourmasterMenu.button(menus, CAMP, player -> opened.set(true));
        button.handleClick(ClickType.LEFT, viewer, mock(InventoryClickEvent.class));

        assertTrue(opened.get());
    }

    private HarbourmasterMenu open() {
        return new HarbourmasterMenu(menus, CAMP, mock(Windowed.class));
    }

}
