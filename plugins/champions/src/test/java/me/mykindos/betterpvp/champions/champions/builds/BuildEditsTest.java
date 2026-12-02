package me.mykindos.betterpvp.champions.champions.builds;

import me.mykindos.betterpvp.champions.champions.builds.menus.events.ApplyBuildEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillEquipEvent;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillUpdateEvent;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** How spending points, swapping skills and switching builds change a build, and the events each change fires. */
@DisplayName("Editing a build")
class BuildEditsTest {

    private final Player player = mock(Player.class);
    private final List<Event> fired = new ArrayList<>();
    private final RoleBuild build = new RoleBuild(1, UUID.randomUUID(), Role.KNIGHT, 1);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        final PluginManager plugins = mock(PluginManager.class);
        doAnswer(call -> fired.add(call.getArgument(0))).when(plugins).callEvent(any());
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("raising a skill puts it in its slot at level 1, then levels it, one point each, up to its max")
    void raisingSpendsOnePointPerLevelUpToTheMax() {
        final Skill riposte = skill("Riposte", SkillType.SWORD, 3);

        assertTrue(BuildEdits.raise(player, build, riposte));
        assertTrue(BuildEdits.raise(player, build, riposte));
        assertTrue(BuildEdits.raise(player, build, riposte));
        assertFalse(BuildEdits.raise(player, build, riposte), "already at its max level");

        assertEquals(3, build.getSwordSkill().getLevel());
        assertEquals(RoleBuild.MAX_POINTS - 3, build.getPoints());
        assertEquals(List.of(SkillEquipEvent.class, SkillUpdateEvent.class, SkillUpdateEvent.class), types());
    }

    @Test
    @DisplayName("a build with no points left cannot raise anything")
    void noPointsNoRaise() {
        build.setPoints(0);

        assertFalse(BuildEdits.raise(player, build, skill("Riposte", SkillType.SWORD, 5)));
        assertNull(build.getSwordSkill());
    }

    @Test
    @DisplayName("a disabled skill cannot be raised")
    void aDisabledSkillCannotBeRaised() {
        final Skill disabled = skill("Riposte", SkillType.SWORD, 5);
        when(disabled.isEnabled()).thenReturn(false);

        assertFalse(BuildEdits.raise(player, build, disabled));
        assertEquals(RoleBuild.MAX_POINTS, build.getPoints());
        assertTrue(fired.isEmpty());
    }

    @Test
    @DisplayName("raising another skill for a filled slot refunds and dequips the one there")
    void anotherSkillReplacesTheSlotAndRefunds() {
        final Skill riposte = skill("Riposte", SkillType.SWORD, 5);
        final Skill hiltSmash = skill("Hilt Smash", SkillType.SWORD, 5);
        BuildEdits.raise(player, build, riposte);
        BuildEdits.raise(player, build, riposte);

        assertTrue(BuildEdits.raise(player, build, hiltSmash));

        assertSame(hiltSmash, build.getSwordSkill().getSkill());
        assertEquals(1, build.getSwordSkill().getLevel());
        assertEquals(RoleBuild.MAX_POINTS - 1, build.getPoints());
        assertEquals(List.of(SkillEquipEvent.class, SkillUpdateEvent.class, SkillDequipEvent.class,
                SkillEquipEvent.class), types());
    }

    @Test
    @DisplayName("a skill held in the slot gives way and its points become free")
    void aHeldSkillGivesWay() {
        build.holdSkill(SkillType.SWORD, "Disabled Skill,3", 3);
        assertEquals(RoleBuild.MAX_POINTS - 3, build.getPoints());

        BuildEdits.raise(player, build, skill("Riposte", SkillType.SWORD, 5));

        assertNull(build.getHeldSkill(SkillType.SWORD));
        assertEquals(RoleBuild.MAX_POINTS - 1, build.getPoints());
    }

    @Test
    @DisplayName("choosing an equipped skill takes it out and refunds it, choosing another equips it")
    void choosingToggles() {
        final Skill riposte = skill("Riposte", SkillType.SWORD, 5);
        assertTrue(BuildEdits.choose(player, build, riposte));
        BuildEdits.raise(player, build, riposte);

        assertTrue(BuildEdits.choose(player, build, riposte));

        assertNull(build.getSwordSkill());
        assertEquals(RoleBuild.MAX_POINTS, build.getPoints());
        assertEquals(SkillDequipEvent.class, types().getLast());
    }

    @Test
    @DisplayName("resetting refunds every point, held skills included, and dequips each skill")
    void resettingRefundsEverything() {
        BuildEdits.raise(player, build, skill("Riposte", SkillType.SWORD, 5));
        BuildEdits.raise(player, build, skill("Bulls Charge", SkillType.AXE, 5));
        build.holdSkill(SkillType.PASSIVE_A, "Disabled Skill,2", 2);
        fired.clear();

        BuildEdits.reset(player, build);

        assertTrue(build.getActiveSkills().isEmpty());
        assertNull(build.getHeldSkill(SkillType.PASSIVE_A));
        assertEquals(RoleBuild.MAX_POINTS, build.getPoints());
        assertEquals(List.of(SkillDequipEvent.class, SkillDequipEvent.class), types());
    }

    @Test
    @DisplayName("a random build puts one enabled skill in each slot that has any")
    void randomFillsEachSlotWithAnEnabledSkill() {
        final Skill disabled = skill("Off", SkillType.AXE, 5);
        when(disabled.isEnabled()).thenReturn(false);
        final Skill axe = skill("Bulls Charge", SkillType.AXE, 5);
        final Skill sword = skill("Riposte", SkillType.SWORD, 5);

        BuildEdits.randomize(player, build, Map.of(SkillType.SWORD, List.of(sword), SkillType.AXE, List.of(disabled, axe),
                SkillType.BOW, List.of()));

        assertSame(sword, build.getSwordSkill().getSkill());
        assertSame(axe, build.getAxeSkill().getSkill());
        assertNull(build.getBow());
        assertEquals(RoleBuild.MAX_POINTS - 2, build.getPoints());
    }

    @Test
    @DisplayName("equipping a build makes it the role's active one, and an unknown build changes nothing")
    void equippingSwitchesTheActiveBuild() {
        final GamerBuilds builds = new GamerBuilds(mock(Client.class));
        final RoleBuild first = new RoleBuild(1, UUID.randomUUID(), Role.KNIGHT, 1);
        final RoleBuild second = new RoleBuild(1, UUID.randomUUID(), Role.KNIGHT, 2);
        builds.getBuilds().addAll(List.of(first, second));
        builds.activateMissingBuilds();

        assertFalse(BuildEdits.equip(player, builds, Role.KNIGHT, 9));
        assertTrue(BuildEdits.equip(player, builds, Role.KNIGHT, 2));

        assertSame(second, builds.getActiveBuild(Role.KNIGHT));
        assertTrue(second.isActive());
        assertFalse(first.isActive());
        final ApplyBuildEvent applied = (ApplyBuildEvent) fired.getLast();
        assertSame(first, applied.getOldBuild());
        assertSame(second, applied.getNewBuild());
    }

    @Test
    @DisplayName("a build name is 3 to 15 letters, digits or spaces")
    void buildNames() {
        assertTrue(BuildEdits.isValidName("Tank 2"));
        assertFalse(BuildEdits.isValidName("ab"));
        assertFalse(BuildEdits.isValidName("a".repeat(16)));
        assertFalse(BuildEdits.isValidName("no_underscores"));
    }

    private List<Class<?>> types() {
        return fired.stream().<Class<?>>map(Object::getClass).toList();
    }

    static Skill skill(String name, SkillType type, int maxLevel) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        when(skill.getType()).thenReturn(type);
        when(skill.getMaxLevel()).thenReturn(maxLevel);
        when(skill.isEnabled()).thenReturn(true);
        return skill;
    }
}
