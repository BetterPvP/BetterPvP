package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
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
 * Every global skill is bound to its interaction once, and keeps no listener or updater of its own, so nothing runs
 * it twice.
 */
class GlobalInteractionsTest {

    private static final List<Class<? extends Skill>> PORTED = List.of(
            BreakFall.class, EnergyPool.class, FastRecovery.class, LevelField.class, Swim.class, Tranquility.class);

    private static final Set<Class<?>> INTERACTIONS = Set.of(
            BreakFallInteraction.class, EnergyPoolInteraction.class, FastRecoveryInteraction.class,
            LevelFieldInteraction.class, SwimInteraction.class, TranquilityInteraction.class);

    @Test
    void everyGlobalSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(GlobalInteractions.class.getDeclaredMethods())
                .filter(method -> method.getReturnType() == SkillInteraction.class)
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toList());

        assertEquals(INTERACTIONS, Set.copyOf(bound));
        assertEquals(bound.size(), Set.copyOf(bound).size(), "bound twice");
    }

    @Test
    void everyLoadedGlobalSkillIsPorted() {
        // Each bound skill is the one parameter of its @Binds method
        final Set<Class<?>> loaded = Arrays.stream(GlobalSkillsModule.class.getDeclaredMethods())
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toSet());
        assertEquals(loaded, Set.copyOf(PORTED));
    }

    @Test
    void portedSkillsKeepNoHandlerOfTheirOwn() {
        for (Class<?> skill : PORTED) {
            // PassiveSkill is a Listener itself; what matters is that no handler is left
            if (!PassiveSkill.class.isAssignableFrom(skill)) {
                assertFalse(Listener.class.isAssignableFrom(skill), skill.getSimpleName() + " is still a listener");
            }
            for (Method method : skill.getDeclaredMethods()) {
                assertFalse(method.isAnnotationPresent(EventHandler.class), skill.getSimpleName() + "." + method.getName());
                assertFalse(method.isAnnotationPresent(UpdateEvent.class), skill.getSimpleName() + "." + method.getName());
            }
        }
    }
}
