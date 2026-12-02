package me.mykindos.betterpvp.core.supplycrate;

import me.mykindos.betterpvp.core.framework.feature.FeatureChecks;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The supply crates feature")
class SupplyCratesFeatureTest {

    @Test
    @DisplayName("registers every listener, item and reload hook in the supplycrate package")
    void registersEveryHandler() {
        assertEquals(Set.of(), FeatureChecks.unboundHandlers("me.mykindos.betterpvp.core.supplycrate",
                Reloadable.class, BaseItem.class));
    }

}
