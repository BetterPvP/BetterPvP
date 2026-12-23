package me.mykindos.betterpvp.champions.champions.builds.screen;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.GamerBuilds;
import me.mykindos.betterpvp.champions.champions.builds.RoleBuild;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionHandler;
import me.mykindos.betterpvp.core.menu.dialog.screen.ActionResult;
import me.mykindos.betterpvp.core.menu.dialog.screen.GuiScreens;
import me.mykindos.betterpvp.core.menu.dialog.screen.ScreenState;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Which page follows which click, from a first build to a changed skill. */
@DisplayName("Moving through the build menus")
class SkillScreensTest {

    private final Player player = mock(Player.class);
    private final GuiScreens gui = mock(GuiScreens.class);
    private final RoleManager roles = mock(RoleManager.class);
    private final GamerBuilds builds = new GamerBuilds(mock(Client.class));
    private final Skill riposte = skill("Riposte", SkillType.SWORD);
    private final Skill hiltSmash = skill("Hilt Smash", SkillType.SWORD);
    private final Skill upheaval = skill("Upheaval", SkillType.AXE);
    private final Skill thorns = skill("Thorns", SkillType.PASSIVE_A);
    private MockedStatic<Bukkit> bukkit;
    private SkillScreens screens;
    private RoleBuild worn;
    private RoleBuild empty;

    private String page;
    private ScreenState state;
    private Map<String, ActionHandler> bindings;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
        when(player.locale()).thenReturn(Locale.ENGLISH);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());

        worn = new RoleBuild(1, player.getUniqueId(), Role.KNIGHT, 1);
        worn.setSkill(SkillType.SWORD, riposte, 1);
        worn.setSkill(SkillType.AXE, upheaval, 1);
        worn.setSkill(SkillType.PASSIVE_A, thorns, 1);
        empty = new RoleBuild(1, player.getUniqueId(), Role.KNIGHT, 2);
        builds.getBuilds().addAll(List.of(worn, empty));
        builds.getActiveBuilds().put(Role.KNIGHT.getName(), worn);

        final BuildManager buildManager = mock(BuildManager.class);
        when(buildManager.getObject(any(UUID.class))).thenReturn(Optional.of(builds));
        when(roles.getRole(player)).thenReturn(Optional.of(Role.KNIGHT));
        when(roles.getLastEquippedRole(player)).thenReturn(Optional.empty());
        final ChampionsSkillManager skills = mock(ChampionsSkillManager.class);
        when(skills.getSkillsForRole(Role.KNIGHT)).thenReturn(new ArrayList<>(List.of(riposte, hiltSmash, upheaval, thorns)));
        when(gui.hasSprite(anyString(), anyString(), anyInt(), anyInt())).thenReturn(true);
        final SkillTips tips = mock(SkillTips.class);
        when(tips.skill(any(), any())).thenReturn(Component.empty());
        doAnswer(call -> {
            page = call.getArgument(1);
            state = new ScreenState(call.getArgument(2));
            bindings = call.getArgument(3);
            return null;
        }).when(gui).open(any(Player.class), anyString(), anyMap(), anyMap());
        screens = new SkillScreens(gui, buildManager, roles, new BuildPages(gui, skills, tips));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("the menu opens on the worn build, or on the classes when no class was worn yet")
    void opensOnTheWornBuild() {
        screens.openClasses(player);
        assertEquals("champions:build", page);
        assertEquals(1, state.get("build"));

        when(roles.getRole(player)).thenReturn(Optional.empty());
        screens.openClasses(player);
        assertEquals("champions:classes", page);
    }

    @Test
    @DisplayName("an empty build is filled slot by slot and ends on its build page")
    void anEmptyBuildFillsSlotBySlot() {
        screens.openClasses(player);
        click("look", Map.of("build", 2));
        assertEquals("champions:build_pick", page);
        assertEquals("SWORD", state.get("slot"));

        click("pick", Map.of("skill", "Riposte"));
        assertEquals("AXE", state.get("slot"));
        click("pick", Map.of("skill", "Upheaval"));
        assertEquals("PASSIVE_A", state.get("slot"));
        click("pick", Map.of("skill", "Thorns"));

        assertEquals("champions:build", page);
        assertEquals(2, state.get("build"));
        assertSame(riposte, empty.getSwordSkill().getSkill());
    }

    @Test
    @DisplayName("changing one skill of a filled build returns to it after one pick")
    void changingOneSkillReturns() {
        screens.openClasses(player);
        click("change", Map.of("slot", "SWORD"));
        click("pick", Map.of("skill", "Hilt Smash"));

        assertEquals("champions:build", page);
        assertSame(hiltSmash, worn.getSwordSkill().getSkill());
    }

    @Test
    @DisplayName("picking the skill already in the slot keeps it")
    void pickingTheSameSkillKeepsIt() {
        screens.openClasses(player);
        click("change", Map.of("slot", "SWORD"));
        click("pick", Map.of("skill", "Riposte"));

        assertEquals("champions:build", page);
        assertEquals(1, worn.getSwordSkill().getLevel());
    }

    @Test
    @DisplayName("back goes one slot back, and from the first slot to the worn build")
    void backGoesOneSlotBack() {
        screens.openClasses(player);
        click("look", Map.of("build", 2));
        click("pick", Map.of("skill", "Riposte"));
        click("leave", Map.of());
        assertEquals("SWORD", state.get("slot"));

        empty.setSkill(SkillType.SWORD, null);
        click("leave", Map.of());
        assertEquals("champions:build", page);
        assertEquals(1, state.get("build"));
        assertNull(empty.getSwordSkill());
    }

    @Test
    @DisplayName("coins show which build is worn, filled or empty")
    void coinsShowEachBuild() {
        screens.openClasses(player);

        final List<Map<String, Object>> coins = state.get("coins", List.of());
        assertEquals(List.of("armoury/coin_1_on", "armoury/coin_2_empty"), coins.stream().map(coin -> coin.get("icon")).toList());
    }

    private void click(String action, Map<String, Object> args) {
        final ActionResult result = bindings.get(action).handle(new ActionHandler.Context(player, state, args));
        if (result.getKind() == ActionResult.Kind.UPDATE) {
            result.getChange().accept(state);
        }
    }

    private static Skill skill(String name, SkillType type) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(type);
        when(skill.getMaxLevel()).thenReturn(5);
        when(skill.isEnabled()).thenReturn(true);
        when(skill.getIcon()).thenReturn(Key.key("betterpvp", "menu/gui/classes/skills/" + name.toLowerCase().replace(' ', '_')));
        when(skill.getDisplayName()).thenReturn(Component.text(name));
        when(skill.getSummary()).thenReturn(Component.text(name));
        return skill;
    }
}
