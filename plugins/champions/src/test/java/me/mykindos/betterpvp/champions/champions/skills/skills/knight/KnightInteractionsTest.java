package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsCharge;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsChargeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxe;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.UnstoppableForce;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.UnstoppableForceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.Upheaval;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.UpheavalInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Cleave;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.CleaveInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.DeflectionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Fortitude;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.FortitudeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.HoldPosition;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.HoldPositionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Rally;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.RallyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Sacrifice;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.SacrificeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.SwordsmanshipInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Thorns;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.ThornsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Vengeance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.VengeanceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Battlebind;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.BattlebindInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStance;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStanceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmash;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Ride;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.RideInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.Riposte;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.RiposteInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.VanguardsMight;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.VanguardsMightInteraction;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.InteractSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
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
 * Every knight skill is bound to its interaction once, and keeps no listener or click behaviour of its own, so nothing
 * runs it twice. The channels and toggles keep reading as channels and toggles.
 */
class KnightInteractionsTest {

    private static final List<Class<? extends Skill>> PORTED = List.of(
            BullsCharge.class, MagneticAxe.class, ShieldSmash.class, UnstoppableForce.class, Upheaval.class,
            Battlebind.class, DefensiveStance.class, HiltSmash.class, Ride.class, Riposte.class,
            VanguardsMight.class, Cleave.class, Deflection.class, Fortitude.class, HoldPosition.class, Rally.class,
            Sacrifice.class, Swordsmanship.class, Thorns.class, Vengeance.class);

    private static final Set<Class<?>> INTERACTIONS = Set.of(
            BullsChargeInteraction.class, MagneticAxeInteraction.class, ShieldSmashInteraction.class,
            UnstoppableForceInteraction.class, UpheavalInteraction.class, BattlebindInteraction.class,
            DefensiveStanceInteraction.class, HiltSmashInteraction.class, RideInteraction.class,
            RiposteInteraction.class, VanguardsMightInteraction.class, CleaveInteraction.class,
            DeflectionInteraction.class, FortitudeInteraction.class, HoldPositionInteraction.class,
            RallyInteraction.class, SacrificeInteraction.class, SwordsmanshipInteraction.class,
            ThornsInteraction.class, VengeanceInteraction.class);

    @Test
    void everyKnightSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(KnightInteractions.class.getDeclaredMethods())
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
            for (Method method : skill.getDeclaredMethods()) {
                assertFalse(method.isAnnotationPresent(EventHandler.class), skill.getSimpleName() + "." + method.getName());
            }
        }
    }

    @Test
    void channelsAndTogglesStillReadAsSuch() {
        for (Class<?> channel : List.of(DefensiveStance.class, Riposte.class, UnstoppableForce.class,
                VanguardsMight.class)) {
            assertTrue(ChannelledSkill.class.isAssignableFrom(channel), channel.getSimpleName() + " is a channel");
        }
        for (Class<?> toggle : List.of(HoldPosition.class, Rally.class)) {
            assertTrue(ToggledSkill.class.isAssignableFrom(toggle), toggle.getSimpleName() + " is a toggle");
        }
    }
}
