package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.BlinkInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Flash;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.FlashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.LeapInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.BackstabInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ShockingStrikes;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ShockingStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ViperStrikes;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ViperStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.MarkedForDeath;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.MarkedForDeathInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SilencingArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SilencingArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SmokeArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SmokeArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.ToxicArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.ToxicArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.PhantomBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.PhantomBladeInteraction;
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

/**
 * The assassin skills moved onto interactions are each bound once, and keep no listener or click behaviour of their
 * own, so nothing runs them twice.
 */
class AssassinInteractionsTest {

    private static final List<Class<?>> PORTED = List.of(Leap.class, Blink.class, Flash.class, Backstab.class,
            ShockingStrikes.class, ViperStrikes.class, PhantomBlade.class, SilencingArrow.class, MarkedForDeath.class,
            SmokeArrow.class, ToxicArrow.class);

    @Test
    void everyPortedSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(AssassinInteractions.class.getDeclaredMethods())
                .filter(method -> method.getReturnType() == SkillInteraction.class)
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toList());

        assertEquals(Set.of(LeapInteraction.class, BlinkInteraction.class, FlashInteraction.class,
                BackstabInteraction.class, ShockingStrikesInteraction.class, ViperStrikesInteraction.class,
                PhantomBladeInteraction.class, SilencingArrowInteraction.class, MarkedForDeathInteraction.class,
                SmokeArrowInteraction.class, ToxicArrowInteraction.class),
                Set.copyOf(bound));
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
            for (Method method : skill.getDeclaredMethods()) {
                assertFalse(method.isAnnotationPresent(EventHandler.class), skill.getSimpleName() + "." + method.getName());
            }
        }
    }
}
