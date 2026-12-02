package me.mykindos.betterpvp.champions.champions.builds;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static me.mykindos.betterpvp.champions.champions.builds.BuildEditsTest.skill;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

/** A build's slots, the points its held skills reserve, and how it compares, copies and shows itself. */
@DisplayName("A build")
class RoleBuildTest {

    private final UUID player = UUID.randomUUID();
    private final Skill riposte = displayed(skill("Riposte", SkillType.SWORD, 5));
    private final Skill charge = displayed(skill("Bulls Charge", SkillType.AXE, 5));

    @Test
    @DisplayName("lists its filled slots in slot order, and traits have no slot")
    void filledSlotsInOrder() {
        final RoleBuild build = new RoleBuild(1, player, Role.KNIGHT, 1);
        build.setSkill(SkillType.GLOBAL, displayed(skill("Swim", SkillType.GLOBAL, 1)), 1);
        build.setSkill(SkillType.AXE, charge, 2);
        build.setSkill(SkillType.SWORD, riposte, 1);
        build.setSkill(SkillType.PASSIVE_B, displayed(skill("Fury", SkillType.PASSIVE_B, 3)), 1);
        build.setSkill(SkillType.TRAIT, displayed(skill("Trait", SkillType.TRAIT, 1)), 1);

        assertEquals(List.of("Riposte", "Bulls Charge", "Fury", "Swim"),
                build.getActiveSkills().stream().map(slotted -> slotted.getSkill().getName()).toList());
        assertNull(build.getBuildSkill(SkillType.TRAIT));
    }

    @Test
    @DisplayName("a held skill reserves its points until it is released or replaced")
    void heldSkillsReservePoints() {
        final RoleBuild build = new RoleBuild(1, player, Role.KNIGHT, 1);
        build.holdSkill(SkillType.SWORD, "Old Skill,4", 4);
        build.holdSkill(SkillType.AXE, "Other Skill,2", 2);
        assertEquals(RoleBuild.MAX_POINTS - 6, build.getPoints());
        assertEquals(new RoleBuild.HeldSkill("Old Skill,4", 4), build.getHeldSkill(SkillType.SWORD));

        build.releaseHeldSkill(SkillType.SWORD);
        build.releaseHeldSkill(SkillType.BOW);
        build.setSkill(SkillType.AXE, charge, 1);

        assertEquals(RoleBuild.MAX_POINTS, build.getPoints(), "replacing the axe slot released its held skill");
        assertNull(build.getHeldSkill(SkillType.AXE));
    }

    @Test
    @DisplayName("deleting it empties every slot and gives back every point")
    void deletingEmptiesIt() {
        final RoleBuild build = new RoleBuild(1, player, Role.KNIGHT, 1);
        build.setSkill(SkillType.SWORD, riposte, 3);
        build.takePoints(3);
        build.holdSkill(SkillType.BOW, "Old Skill,1", 1);

        build.deleteBuild();

        assertTrue(build.getActiveSkills().isEmpty());
        assertNull(build.getHeldSkill(SkillType.BOW));
        assertEquals(RoleBuild.MAX_POINTS, build.getPoints());
    }

    @Test
    @DisplayName("two builds are equal when the role and every slot match")
    void buildsCompareByRoleAndSlots() {
        final RoleBuild build = new RoleBuild(1, player, Role.KNIGHT, 1);
        build.setSkill(SkillType.SWORD, riposte, 2);
        final RoleBuild same = new RoleBuild(1, player, Role.KNIGHT, 2);
        same.setSkill(SkillType.SWORD, riposte, 2);
        final RoleBuild levelled = new RoleBuild(1, player, Role.KNIGHT, 3);
        levelled.setSkill(SkillType.SWORD, riposte, 3);
        final RoleBuild empty = new RoleBuild(1, player, Role.KNIGHT, 4);
        final RoleBuild otherRole = new RoleBuild(1, player, Role.BRUTE, 1);
        otherRole.setSkill(SkillType.SWORD, riposte, 2);

        assertTrue(build.buildEquals(same));
        assertTrue(build.buildEquals(build));
        assertFalse(build.buildEquals(levelled));
        assertFalse(build.buildEquals(empty));
        assertFalse(empty.buildEquals(build));
        assertFalse(build.buildEquals(otherRole));
        assertFalse(build.buildEquals("not a build"));
    }

    @Test
    @DisplayName("a copy has its own slots, so changing it leaves the original alone")
    void aCopyIsIndependent() {
        final RoleBuild build = new RoleBuild(1, player, Role.KNIGHT, 1);
        build.setName("Tank");
        build.setSkill(SkillType.SWORD, riposte, 2);
        build.holdSkill(SkillType.BOW, "Old Skill,1", 1);

        final RoleBuild copy = build.copy();
        copy.getSwordSkill().setLevel(5);

        assertEquals("Tank", copy.getName());
        assertNotSame(build.getSwordSkill(), copy.getSwordSkill());
        assertEquals(2, build.getSwordSkill().getLevel());
        assertEquals(build.getHeldSkill(SkillType.BOW), copy.getHeldSkill(SkillType.BOW));
    }

    @Test
    @DisplayName("shows each skill with its level and a click that opens its description")
    void showsEachSkill() {
        final RoleBuild build = new RoleBuild(1, player, Role.KNIGHT, 1);
        build.setSkill(SkillType.SWORD, riposte, 2);

        final Component sword = build.getBuildSkillComponent(SkillType.SWORD);

        assertEquals("Riposte (2)", plain(sword));
        assertEquals(ClickEvent.runCommand("/skilldescription Riposte 2"), sword.clickEvent());
        assertEquals(Component.empty(), build.getBuildSkillComponent(SkillType.AXE));
        assertTrue(plain(build.getBuildComponent()).contains("Riposte (2)"));
    }

    @Test
    @DisplayName("a slotted skill shows one level higher while boosted, and an empty one shows nothing")
    void aBoostedSkillShowsItsBoostedLevel() {
        final BuildSkill slotted = new BuildSkill(riposte, 2);

        assertEquals("Riposte 2", slotted.getString());
        assertEquals("Riposte (3)", plain(slotted.getComponent(true)));
        assertEquals(Component.empty(), new BuildSkill(null, 1).getComponent());
        assertEquals("", new BuildSkill(null, 1).getString());
        assertSame(riposte, slotted.copy().getSkill());
    }

    /** The text a player reads, without styling. Adventure's plain serializer needs services these tests lack. */
    private static String plain(Component component) {
        final StringBuilder text = new StringBuilder();
        if (component instanceof TextComponent literal) {
            text.append(literal.content());
        }
        component.children().forEach(child -> text.append(plain(child)));
        return text.toString();
    }

    private static Skill displayed(Skill skill) {
        final TextComponent name = Component.text(skill.getName());
        when(skill.getDisplayName()).thenReturn(name);
        when(skill.getDescription(anyInt())).thenReturn(new Component[]{Component.text("Does a thing")});
        return skill;
    }
}
