package me.mykindos.betterpvp.clans;

import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.DeathFrequencyFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.DeathLocalityFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.DistanceFromSafetyFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.FatigueFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.PlayerDeathFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.RepeatKillerFactor;
import me.mykindos.betterpvp.clans.clans.fatigue.punishment.FatiguePunishment;
import me.mykindos.betterpvp.clans.clans.fatigue.punishment.SlownessPunishment;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The fatigue factors and punishments Clans binds. The manager sums the factors and counts active ones, so their order
 * never changes a result, only which ones are bound does.
 */
class FatigueBindingsTest {

    @Test
    void theFiveFactorsAreBound() {
        assertEquals(Set.of(RepeatKillerFactor.class, DeathLocalityFactor.class, DeathFrequencyFactor.class,
                DistanceFromSafetyFactor.class, PlayerDeathFactor.class), boundInto(FatigueFactor.class));
    }

    @Test
    void slownessIsTheOnlyPunishment() {
        assertEquals(Set.of(SlownessPunishment.class), boundInto(FatiguePunishment.class));
    }

    private static Set<Class<?>> boundInto(Class<?> type) {
        return Arrays.stream(ClansModule.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(IntoSet.class) && method.getReturnType() == type)
                .map(method -> method.getParameterTypes()[0])
                .collect(Collectors.toSet());
    }

}
