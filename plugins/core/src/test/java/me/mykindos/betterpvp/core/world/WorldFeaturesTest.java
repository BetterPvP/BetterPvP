package me.mykindos.betterpvp.core.world;

import me.mykindos.betterpvp.core.framework.feature.FeatureChecks;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The world features")
class WorldFeaturesTest {

    // These move to features in their own pull requests and have their own guard tests there
    private static final List<String> MOVED_SEPARATELY = List.of("me.mykindos.betterpvp.core.world.site.",
            "me.mykindos.betterpvp.core.world.schematic.", "me.mykindos.betterpvp.core.world.excursion.");

    @Test
    @DisplayName("register every listener, command and reload hook in the world package")
    void registerEveryHandler() {
        final Set<String> unbound = FeatureChecks.unboundHandlers("me.mykindos.betterpvp.core.world", Reloadable.class)
                .stream()
                .filter(name -> MOVED_SEPARATELY.stream().noneMatch(name::startsWith))
                .collect(Collectors.toSet());
        assertEquals(Set.of(), unbound);
    }

}
