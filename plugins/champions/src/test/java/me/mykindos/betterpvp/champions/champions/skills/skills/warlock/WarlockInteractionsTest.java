package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrier;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrierInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Bloodshed;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodshedInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Cleanse;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.CleanseInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.Clone;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.CloneInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.TormentedSoil;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.TormentedSoilInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.BloodCompass;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.BloodCompassInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Bloodthirst;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.BloodthirstInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Frailty;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.FrailtyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Gravebind;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.GravebindInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Impotence;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.ImpotenceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.Siphon;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SiphonInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBonds;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBondsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphereInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Grasp;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.GraspInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Leech;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.LeechInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.Wreath;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.WreathInteraction;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PrepareSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every warlock skill is bound to its interaction once, and keeps no listener or click behaviour of its own, so
 * nothing runs it twice. The toggles and Leech's prepared hit keep reading as such.
 */
class WarlockInteractionsTest {

    private static final List<Class<? extends Skill>> PORTED = List.of(
            BloodBarrier.class, Bloodshed.class, Cleanse.class, Clone.class, TormentedSoil.class, BloodSphere.class, Grasp.class, Leech.class, Wreath.class, BloodCompass.class, Bloodthirst.class, Frailty.class, Gravebind.class, Impotence.class, Siphon.class, SoulBonds.class);

    private static final Set<Class<?>> INTERACTIONS = Set.of(
            BloodBarrierInteraction.class, BloodshedInteraction.class, CleanseInteraction.class, CloneInteraction.class, TormentedSoilInteraction.class, BloodSphereInteraction.class, GraspInteraction.class, LeechInteraction.class, WreathInteraction.class, BloodCompassInteraction.class, BloodthirstInteraction.class, FrailtyInteraction.class, GravebindInteraction.class, ImpotenceInteraction.class, SiphonInteraction.class, SoulBondsInteraction.class);

    @Test
    void everyWarlockSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(WarlockInteractions.class.getDeclaredMethods())
                .filter(method -> method.getReturnType() == SkillInteraction.class)
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toList());

        assertEquals(INTERACTIONS, Set.copyOf(bound));
        assertEquals(bound.size(), Set.copyOf(bound).size(), "bound twice");
    }

    @Test
    void portedSkillsKeepNoListenerOrClickBehaviour() {
        for (Class<?> skill : PORTED) {
            // PassiveSkill is a Listener itself; what matters is that no handler is left
            if (!PassiveSkill.class.isAssignableFrom(skill)) {
                assertFalse(Listener.class.isAssignableFrom(skill), skill.getSimpleName() + " is still a listener");
            }
            assertFalse(InteractSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still activates on clicks");
            assertFalse(ChannelSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still channels on listeners");
            assertFalse(ToggleSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still toggles on listeners");
            assertFalse(PrepareSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still prepares on listeners");
            assertFalse(ActiveToggleSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still runs on the toggle updater");
            for (Method method : skill.getDeclaredMethods()) {
                assertFalse(method.isAnnotationPresent(EventHandler.class), skill.getSimpleName() + "." + method.getName());
            }
        }
    }

    @Test
    void togglesAndPreparedHitsStillReadAsSuch() {
        for (Class<?> toggle : List.of(BloodCompass.class, Gravebind.class, SoulBonds.class)) {
            assertTrue(ToggledSkill.class.isAssignableFrom(toggle), toggle.getSimpleName() + " is a toggle");
        }
        assertTrue(ActiveToggledSkill.class.isAssignableFrom(SoulBonds.class), "Soul Bonds stays on until toggled off");
        assertTrue(PreparedSkill.class.isAssignableFrom(Leech.class), "Leech is a prepared hit");
    }
}
