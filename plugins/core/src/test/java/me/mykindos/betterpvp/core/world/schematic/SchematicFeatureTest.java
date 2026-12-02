package me.mykindos.betterpvp.core.world.schematic;

import me.mykindos.betterpvp.core.framework.feature.FeatureChecks;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The schematic feature")
class SchematicFeatureTest {

    @Test
    @DisplayName("registers every listener, command and reload hook in the schematic package")
    void registersEveryHandler() {
        assertEquals(Set.of(), FeatureChecks.unboundHandlers("me.mykindos.betterpvp.core.world.schematic",
                Reloadable.class));
    }

}
