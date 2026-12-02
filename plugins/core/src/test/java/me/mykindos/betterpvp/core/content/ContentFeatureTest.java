package me.mykindos.betterpvp.core.content;

import me.mykindos.betterpvp.core.framework.feature.FeatureChecks;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The content feature")
class ContentFeatureTest {

    @Test
    @DisplayName("registers every listener and reload hook in the content package")
    void registersEveryHandler() {
        assertEquals(Set.of(), FeatureChecks.unboundHandlers("me.mykindos.betterpvp.core.content", Reloadable.class));
    }

}
