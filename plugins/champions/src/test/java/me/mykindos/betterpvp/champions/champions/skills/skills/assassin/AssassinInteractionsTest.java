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
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ComboAttack;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ComboAttackInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Recall;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.RecallInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SilencingStrikes;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SilencingStrikesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Evade;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.EvadeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.ExcessiveForce;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.ExcessiveForceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Illusion;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.IllusionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Sever;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.SeverInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Slash;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.SlashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ToggledSkill;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
            SmokeArrow.class, ToxicArrow.class, ComboAttack.class, Recall.class, SilencingStrikes.class,
            SmokeBomb.class, Evade.class, ExcessiveForce.class, Illusion.class, Sever.class, Slash.class);

    @Test
    void everyPortedSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(AssassinInteractions.class.getDeclaredMethods())
                .filter(method -> method.getReturnType() == SkillInteraction.class)
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toList());

        assertEquals(Set.of(LeapInteraction.class, BlinkInteraction.class, FlashInteraction.class,
                BackstabInteraction.class, ShockingStrikesInteraction.class, ViperStrikesInteraction.class,
                PhantomBladeInteraction.class, SilencingArrowInteraction.class, MarkedForDeathInteraction.class,
                SmokeArrowInteraction.class, ToxicArrowInteraction.class, ComboAttackInteraction.class,
                RecallInteraction.class, SilencingStrikesInteraction.class, SmokeBombInteraction.class,
                EvadeInteraction.class, ExcessiveForceInteraction.class, IllusionInteraction.class,
                SeverInteraction.class, SlashInteraction.class),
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

    @Test
    void everyLoadedAssassinSkillIsPorted() {
        final Set<Class<?>> loaded = Set.of(AssassinSkills.class.getDeclaredConstructors()[0].getParameterTypes());
        assertEquals(loaded, Set.copyOf(PORTED));
    }

    @Test
    void channelsAndTogglesStillReadAsThem() {
        for (Class<?> channel : List.of(Evade.class, Illusion.class)) {
            assertTrue(ChannelledSkill.class.isAssignableFrom(channel), channel.getSimpleName());
            assertFalse(ChannelSkill.class.isAssignableFrom(channel), channel.getSimpleName() + " keeps ChannelSkill's listeners");
        }
        for (Class<?> toggle : List.of(Recall.class, SmokeBomb.class)) {
            assertTrue(ToggledSkill.class.isAssignableFrom(toggle), toggle.getSimpleName());
            assertFalse(ToggleSkill.class.isAssignableFrom(toggle), toggle.getSimpleName() + " still toggles on the listener path");
        }
    }
}
