package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SeismicSlam;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SeismicSlamInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Skullsplitter;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SkullsplitterInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Takedown;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.TakedownInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.ThreateningShout;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.ThreateningShoutInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Adrenaline;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.AdrenalineInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Bloodlust;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.BloodlustInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Colossus;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.ColossusInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.CripplingBlow;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.CripplingBlowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Fortify;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.FortifyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Intimidation;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.IntimidationInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Overwhelm;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.OverwhelmInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Stampede;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.StampedeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.BattleTaunt;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.BattleTauntInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHook;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHookInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSword;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSwordInteraction;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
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
 * Every brute skill is bound to its interaction once, and keeps no listener or click behaviour of its own, so nothing
 * runs it twice. Battle Taunt keeps reading as a channel and Flesh Hook as a charge.
 */
class BruteInteractionsTest {

    private static final List<Class<? extends Skill>> PORTED = List.of(
            SeismicSlam.class, Skullsplitter.class, Takedown.class, ThreateningShout.class,
            BattleTaunt.class, FleshHook.class, WhirlwindSword.class,
            Adrenaline.class, Bloodlust.class, Colossus.class, CripplingBlow.class, Fortify.class,
            Intimidation.class, Overwhelm.class, Stampede.class);

    private static final Set<Class<?>> INTERACTIONS = Set.of(
            SeismicSlamInteraction.class, SkullsplitterInteraction.class, TakedownInteraction.class,
            ThreateningShoutInteraction.class, BattleTauntInteraction.class, FleshHookInteraction.class,
            WhirlwindSwordInteraction.class, AdrenalineInteraction.class, BloodlustInteraction.class,
            ColossusInteraction.class, CripplingBlowInteraction.class, FortifyInteraction.class,
            IntimidationInteraction.class, OverwhelmInteraction.class, StampedeInteraction.class);

    @Test
    void everyBruteSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(BruteInteractions.class.getDeclaredMethods())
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
            assertFalse(ChargeSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still charges on listeners");
            for (Method method : skill.getDeclaredMethods()) {
                assertFalse(method.isAnnotationPresent(EventHandler.class), skill.getSimpleName() + "." + method.getName());
            }
        }
    }

    @Test
    void channelsAndChargesStillReadAsSuch() {
        assertTrue(ChannelledSkill.class.isAssignableFrom(BattleTaunt.class), "Battle Taunt is a channel");
        assertTrue(ChargedSkill.class.isAssignableFrom(FleshHook.class), "Flesh Hook is a charge");
        assertTrue(ChargedSkill.class.isAssignableFrom(ChargeSkill.class), "listener charge skills still tag as charges");
    }
}
