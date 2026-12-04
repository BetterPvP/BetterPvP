package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.Agility;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.AgilityInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurst;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurstInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WolfsFury;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WolfsFuryInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.LevitatingShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.LevitatingShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.MarkOfTheWolf;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.MarkOfTheWolfInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.StormSphere;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.StormSphereInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TetherShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TetherShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarbedArrows;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarbedArrowsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Barrage;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BarrageInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BioticQuiver;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.BioticQuiverInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Farshot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.FarshotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HeavyArrows;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HeavyArrowsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HuntersThrill;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.HuntersThrillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Kinetics;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.KineticsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Longshot;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.LongshotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Precision;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.PrecisionInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.Sharpshooter;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.SharpshooterInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.VitalitySpores;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives.VitalitySporesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.Bullseye;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.BullseyeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.Disengage;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.DisengageInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDagger;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDaggerInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WolfsPounce;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WolfsPounceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.types.ChannelledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargedSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PassiveSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileSkillInteraction;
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
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

/**
 * Every ranger skill is bound to its interaction once, and keeps no listener or click behaviour of its own, so nothing
 * runs it twice. The channels, charges and prepared arrows keep reading as such.
 */
class RangerInteractionsTest {

    private static final List<Class<? extends Skill>> PORTED = List.of(
            LevitatingShot.class, ExplosiveArrow.class, NapalmArrow.class, RopedArrow.class, StormSphere.class,
            TetherShot.class, MarkOfTheWolf.class, TriShot.class, Agility.class, WindBurst.class, WolfsFury.class,
            Bullseye.class, Disengage.class, WindDagger.class, WolfsPounce.class, BarbedArrows.class, Barrage.class,
            BioticQuiver.class, Farshot.class, HeavyArrows.class, HuntersThrill.class, Kinetics.class,
            Longshot.class, Precision.class, Sharpshooter.class, VitalitySpores.class);

    private static final Set<Class<?>> INTERACTIONS = Set.of(
            LevitatingShotInteraction.class, ExplosiveArrowInteraction.class, NapalmArrowInteraction.class,
            RopedArrowInteraction.class, StormSphereInteraction.class, TetherShotInteraction.class,
            MarkOfTheWolfInteraction.class, TriShotInteraction.class, AgilityInteraction.class,
            WindBurstInteraction.class, WolfsFuryInteraction.class, BullseyeInteraction.class,
            DisengageInteraction.class, WindDaggerInteraction.class, WolfsPounceInteraction.class,
            BarbedArrowsInteraction.class, BarrageInteraction.class, BioticQuiverInteraction.class,
            FarshotInteraction.class, HeavyArrowsInteraction.class, HuntersThrillInteraction.class,
            KineticsInteraction.class, LongshotInteraction.class, PrecisionInteraction.class,
            SharpshooterInteraction.class, VitalitySporesInteraction.class);

    @Test
    void everyRangerSkillIsBoundExactlyOnce() {
        final List<Class<?>> bound = Arrays.stream(RangerInteractions.class.getDeclaredMethods())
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
            for (Method method : skill.getDeclaredMethods()) {
                assertFalse(method.isAnnotationPresent(EventHandler.class), skill.getSimpleName() + "." + method.getName());
            }
        }
    }

    @Test
    void channelsChargesAndPreparedArrowsStillReadAsSuch() {
        for (Class<?> channel : List.of(Bullseye.class, Disengage.class)) {
            assertTrue(ChannelledSkill.class.isAssignableFrom(channel), channel.getSimpleName() + " is a channel");
        }
        for (Class<?> charge : List.of(WolfsPounce.class, HeavyArrows.class, Barrage.class)) {
            assertTrue(ChargedSkill.class.isAssignableFrom(charge), charge.getSimpleName() + " is a charge");
        }
        for (Class<?> prepared : List.of(LevitatingShot.class, ExplosiveArrow.class, NapalmArrow.class,
                RopedArrow.class, StormSphere.class, TetherShot.class, MarkOfTheWolf.class, TriShot.class)) {
            assertTrue(PreparedArrowSkill.class.isAssignableFrom(prepared), prepared.getSimpleName() + " prepares an arrow");
        }
    }

    @Test
    void ropedArrowFiresOnlyItsOneArrow() {
        // Several arrows would each pull the ranger in turn, so Multishot leaves Roped Arrow alone
        assertFalse(mock(RopedArrowInteraction.class, CALLS_REAL_METHODS).allowsExtraProjectiles());
        for (Class<? extends ProjectileSkillInteraction<?, ?>> other : List.of(NapalmArrowInteraction.class,
                TetherShotInteraction.class, WindDaggerInteraction.class)) {
            assertTrue(mock(other, CALLS_REAL_METHODS).allowsExtraProjectiles(), other.getSimpleName());
        }
    }
}
