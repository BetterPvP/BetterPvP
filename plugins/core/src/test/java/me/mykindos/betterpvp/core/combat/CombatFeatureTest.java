package me.mykindos.betterpvp.core.combat;

import me.mykindos.betterpvp.core.combat.adapters.ModelEngineDamageFeature;
import me.mykindos.betterpvp.core.combat.adapters.MythicMobsDamageFeature;
import me.mykindos.betterpvp.core.combat.listeners.CombatSoundsFeature;
import me.mykindos.betterpvp.core.combat.listeners.mythicmobs.DamageNumbersFeature;
import me.mykindos.betterpvp.core.combat.listeners.mythicmobs.MobHealthBarsFeature;
import me.mykindos.betterpvp.core.combat.listeners.mythicmobs.MythicMobsCombatFeature;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapters;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatFeatureTest {

    private static final Set<Class<?>> FEATURES = Set.of(CombatFeature.class, CombatSoundsFeature.class,
            DamageNumbersFeature.class, ModelEngineDamageFeature.class, MobHealthBarsFeature.class,
            MythicMobsCombatFeature.class, MythicMobsDamageFeature.class);

    /** Nothing scans the combat packages for listeners, so a listener no combat feature takes never runs. */
    @Test
    void theCombatFeaturesBuildEveryCombatListener() {
        final String pkg = CombatFeature.class.getPackageName();
        final Set<String> found = new Reflections(pkg).getSubTypesOf(Listener.class).stream()
                .filter(type -> type.getPackageName().startsWith(pkg))
                .filter(type -> !Modifier.isAbstract(type.getModifiers()) && !type.isInterface())
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> listed = FEATURES.stream()
                .flatMap(feature -> Arrays.stream(feature.getDeclaredConstructors()))
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                .filter(Listener.class::isAssignableFrom)
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(found, listed);
    }

    /**
     * A listener still marked as an adapter would be built a second time by the adapter scan, so the gates sit on the
     * features alone.
     */
    @Test
    void noCombatListenerCarriesItsOwnPluginGate() {
        final Set<String> gated = FEATURES.stream()
                .flatMap(feature -> Arrays.stream(feature.getDeclaredConstructors()))
                .flatMap(constructor -> Stream.of(constructor.getParameterTypes()))
                .filter(type -> type.isAnnotationPresent(PluginAdapter.class)
                        || type.isAnnotationPresent(PluginAdapters.class))
                .map(Class::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertTrue(gated.isEmpty(), "Gated on their own: " + gated);
    }

}
