package me.mykindos.betterpvp.clans.world.camp.menu;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.world.camp.CampPermissions;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionAction;
import me.mykindos.betterpvp.core.world.settler.SettlerAction;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.EnumSet;

import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.click;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.loreMentions;
import static me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The camp permissions grid: one row per rank and one toggle per action, a row for allies, and a settlers page. The
 * leader's row always allows everything, and only an editor can flip a toggle.
 */
class CampPermissionsMenuTest {

    private static final long CLAN = 7;
    /** Rows are leader, admin, member, recruit, then allies, and the first column of each row is its label. */
    private static final int ADMIN_BUILD = 9 + 1;
    private static final int LEADER_BUILD = 1;
    private static final int ALLY_BUILD = 4 * 9 + 1;
    private static final int ALLY_CONTAINERS = 4 * 9 + 8;

    private PluginHarness<Clans, ClansComponent> harness;
    private final CampPermissions permissions = mock(CampPermissions.class);
    private PlayerMock leader;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        leader = harness.join("Leader");
        when(permissions.granted(CLAN, ClanMember.MemberRank.LEADER)).thenReturn(EnumSet.allOf(ConstructionAction.class));
        when(permissions.granted(CLAN, ClanMember.MemberRank.ADMIN)).thenReturn(EnumSet.of(ConstructionAction.BUILD));
        when(permissions.granted(CLAN, ClanMember.MemberRank.MEMBER)).thenReturn(EnumSet.noneOf(ConstructionAction.class));
        when(permissions.granted(CLAN, ClanMember.MemberRank.RECRUIT)).thenReturn(EnumSet.noneOf(ConstructionAction.class));
        when(permissions.allyActions(CLAN)).thenReturn(EnumSet.noneOf(ConstructionAction.class));
        when(permissions.settlerActions(anyLong(), any())).thenReturn(EnumSet.noneOf(SettlerAction.class));
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void eachToggleShowsWhetherTheRankMayActAndTheLeadersRowIsFixed() {
        final CampPermissionsMenu menu = new CampPermissionsMenu(CLAN, permissions, true);

        assertEquals(Material.LIME_DYE, view(menu, ADMIN_BUILD).orElseThrow().getMaterial());
        assertEquals(Material.GRAY_DYE, view(menu, ADMIN_BUILD + 9).orElseThrow().getMaterial(), "Members can't build");
        assertTrue(loreMentions(view(menu, LEADER_BUILD).orElseThrow(), "clans.camp.menu.permissions.leader_always"));

        click(menu, LEADER_BUILD, leader, ClickType.LEFT);
        verify(permissions, never()).set(anyLong(), any(), any(ConstructionAction.class), anyBoolean());
    }

    @Test
    void anEditorFlipsARanksActionAndTheAlliesRow() {
        final CampPermissionsMenu menu = new CampPermissionsMenu(CLAN, permissions, true);

        click(menu, ADMIN_BUILD, leader, ClickType.LEFT);
        verify(permissions).set(CLAN, ClanMember.MemberRank.ADMIN, ConstructionAction.BUILD, false);

        click(menu, ALLY_BUILD, leader, ClickType.LEFT);
        verify(permissions).setAlly(CLAN, ConstructionAction.BUILD, true);

        click(menu, ALLY_CONTAINERS, leader, ClickType.LEFT);
        verify(permissions).setAllyContainers(CLAN, true);
    }

    @Test
    void someoneWhoCannotEditOnlyLooks() {
        final CampPermissionsMenu menu = new CampPermissionsMenu(CLAN, permissions, false);

        click(menu, ADMIN_BUILD, leader, ClickType.LEFT);
        click(menu, ALLY_CONTAINERS, leader, ClickType.LEFT);

        verify(permissions, never()).set(anyLong(), any(), any(ConstructionAction.class), anyBoolean());
        verify(permissions, never()).setAllyContainers(anyLong(), anyBoolean());
    }

    @Test
    void theSettlersPageGrantsSettlerActionsPerRank() {
        final CampPermissionsMenu menu = new CampPermissionsMenu(CLAN, permissions, true,
                CampPermissionsMenu.Page.SETTLERS, null);

        click(menu, 9 + 1, leader, ClickType.LEFT);
        verify(permissions).set(CLAN, ClanMember.MemberRank.ADMIN, SettlerAction.values()[0], true);

        click(menu, 1, leader, ClickType.LEFT);
        verify(permissions, never()).set(CLAN, ClanMember.MemberRank.LEADER, SettlerAction.values()[0], true);
    }

    @Test
    void theOtherPageOpensFromItsTab() {
        final CampPermissionsMenu menu = new CampPermissionsMenu(CLAN, permissions, true);

        verify(permissions, never()).settlerActions(anyLong(), any());
        click(menu, 5 * 9 + 5, leader, ClickType.LEFT);
        verify(permissions, atLeastOnce()).settlerActions(CLAN, ClanMember.MemberRank.ADMIN);
    }

}
