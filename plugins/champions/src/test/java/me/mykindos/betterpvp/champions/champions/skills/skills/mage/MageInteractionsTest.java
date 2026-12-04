package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.DefensiveAura;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.DefensiveAuraInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlast;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlastInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.Fissure;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FissureInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrison;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrisonInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.LightningOrb;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.LightningOrbInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.Rupture;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.RuptureInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ArcticArmour;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ArcticArmourInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.GlacialBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.GlacialBladeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.HolyLight;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.HolyLightInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.Immolate;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ImmolateInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MagmaBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MagmaBladeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MoltenShield;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.MoltenShieldInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.NullBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.NullBladeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.RootingAxe;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.RootingAxeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.Void;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.VoidInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Blizzard;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.BlizzardInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.BlockToss;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.BlockTossInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Inferno;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.InfernoInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Pestilence;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.PestilenceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.StaticLazer;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.StaticLazerInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.Swarm;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.SwarmInteraction;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggleSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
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
 * Every mage skill is bound to its interaction once, and keeps no listener or click behaviour of its own, so nothing
 * runs it twice. The channels, charges and toggles keep reading as such.
 */
class MageInteractionsTest {

    private static final List<Class<? extends Skill>> PORTED = List.of(
            DefensiveAura.class, FireBlast.class, Fissure.class, IcePrison.class, LightningOrb.class, Rupture.class,
            Blizzard.class, BlockToss.class, Inferno.class, Pestilence.class, StaticLazer.class, Swarm.class,
            ArcticArmour.class, GlacialBlade.class, HolyLight.class, Immolate.class, MagmaBlade.class,
            MoltenShield.class, NullBlade.class, RootingAxe.class, Void.class);

    private static final Set<Class<?>> INTERACTIONS = Set.of(
            DefensiveAuraInteraction.class, FireBlastInteraction.class, FissureInteraction.class,
            IcePrisonInteraction.class, LightningOrbInteraction.class, RuptureInteraction.class,
            BlizzardInteraction.class, BlockTossInteraction.class, InfernoInteraction.class,
            PestilenceInteraction.class, StaticLazerInteraction.class, SwarmInteraction.class,
            ArcticArmourInteraction.class, GlacialBladeInteraction.class, HolyLightInteraction.class,
            ImmolateInteraction.class, MagmaBladeInteraction.class, MoltenShieldInteraction.class,
            NullBladeInteraction.class, RootingAxeInteraction.class, VoidInteraction.class);

    @Test
    void everyMageSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(MageInteractions.class.getDeclaredMethods())
                .filter(method -> method.getReturnType() == SkillInteraction.class)
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toList());

        assertEquals(INTERACTIONS, Set.copyOf(bound));
        assertEquals(bound.size(), Set.copyOf(bound).size(), "bound twice");
        assertEquals(PORTED.size(), INTERACTIONS.size(), "one interaction per skill");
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
            assertFalse(ToggleSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still toggles on listeners");
            assertFalse(ActiveToggleSkill.class.isAssignableFrom(skill), skill.getSimpleName() + " still ticks on listeners");
            for (Class<?> type = skill; type != Skill.class; type = type.getSuperclass()) {
                for (Method method : type.getDeclaredMethods()) {
                    assertFalse(method.isAnnotationPresent(EventHandler.class),
                            skill.getSimpleName() + "." + method.getName());
                }
            }
        }
    }

    @Test
    void channelsChargesAndTogglesStillReadAsSuch() {
        for (Class<?> channel : List.of(Blizzard.class, Inferno.class, Pestilence.class, Swarm.class)) {
            assertTrue(ChannelledSkill.class.isAssignableFrom(channel), channel.getSimpleName() + " is a channel");
        }
        for (Class<?> charge : List.of(StaticLazer.class, BlockToss.class)) {
            assertTrue(ChargedSkill.class.isAssignableFrom(charge), charge.getSimpleName() + " is a charge");
        }
        for (Class<?> toggle : List.of(ArcticArmour.class, Immolate.class, Void.class)) {
            assertTrue(ToggledSkill.class.isAssignableFrom(toggle), toggle.getSimpleName() + " is a toggle");
            assertTrue(ActiveToggledSkill.class.isAssignableFrom(toggle), toggle.getSimpleName() + " drains while on");
        }
    }
}
