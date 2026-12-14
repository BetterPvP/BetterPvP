package me.mykindos.betterpvp.clans.world.spawn;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Spawn builds without ModelEngine, and its cannons come only with it. */
@DisplayName("Spawn's cannons")
class SpawnCannonFeatureTest {

    @Test
    @DisplayName("come from a feature that needs ModelEngine")
    void cannonFeatureNeedsModelEngine() {
        final Set<String> needs = Arrays.stream(SpawnCannonFeature.class.getAnnotationsByType(PluginAdapter.class))
                .map(PluginAdapter::value).collect(Collectors.toSet());
        assertEquals(Set.of("Mapper", "ModelEngine"), needs);
    }

    @Test
    @DisplayName("are not something Spawn itself needs")
    void spawnTakesNoCannonService() {
        final Constructor<?> constructor = Arrays.stream(Spawn.class.getDeclaredConstructors())
                .filter(candidate -> candidate.isAnnotationPresent(Inject.class)).findFirst().orElseThrow();
        assertFalse(Arrays.asList(constructor.getParameterTypes()).contains(CannonService.class));
    }
}
