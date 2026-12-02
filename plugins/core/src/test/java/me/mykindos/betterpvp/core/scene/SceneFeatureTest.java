package me.mykindos.betterpvp.core.scene;

import me.mykindos.betterpvp.core.framework.feature.FeatureChecks;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The scene features")
class SceneFeatureTest {

    @Test
    @DisplayName("register every listener, command and reload hook in the scene package")
    void registerEveryHandler() {
        assertEquals(Set.of(), FeatureChecks.unboundHandlers("me.mykindos.betterpvp.core.scene", Reloadable.class));
    }

}
