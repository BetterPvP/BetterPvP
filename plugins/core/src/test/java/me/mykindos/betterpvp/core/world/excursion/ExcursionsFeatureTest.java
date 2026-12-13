package me.mykindos.betterpvp.core.world.excursion;

import me.mykindos.betterpvp.core.framework.feature.FeatureChecks;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The excursions feature")
class ExcursionsFeatureTest {

    @Test
    @DisplayName("registers every listener, command and reload hook in the excursion package")
    void registersEveryHandler() {
        assertEquals(Set.of(), FeatureChecks.unboundHandlers("me.mykindos.betterpvp.core.world.excursion",
                Reloadable.class));
    }

}
