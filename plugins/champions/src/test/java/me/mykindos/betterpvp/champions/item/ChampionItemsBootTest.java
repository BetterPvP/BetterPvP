package me.mykindos.betterpvp.champions.item;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Every Champions item is built, registered under its own key and reads its config, feature by feature, as a server
 * that runs that feature does.
 */
class ChampionItemsBootTest {

    private PluginHarness<Champions, ChampionsComponent> harness;

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    // The katana needs ModelEngine, which a test server doesn't have, so its feature never runs here
    @ParameterizedTest
    @ValueSource(classes = {ArmorFeature.class, LegendsFeature.class, SuppliesFeature.class, WeaponsFeature.class})
    void everyItemIsRegisteredAndReadsItsConfig(Class<?> featureType) {
        harness = ChampionsHarness.boot(featureType);
        final Feature feature = harness.getComponent().features().get(featureType).get();
        final Collection<BaseItem> items = feature.content().getItems();
        final ItemRegistry registry = harness.getServices().itemRegistry();

        assertFalse(items.isEmpty(), featureType.getSimpleName() + " has items");
        for (BaseItem item : items) {
            assertNotNull(registry.getKey(item), item.getClass().getSimpleName() + " is registered");
            assertSame(item, registry.getItem(registry.getKey(item)), item.getClass().getSimpleName() + " is its key's item");
        }
        for (Reloadable reloadable : feature.reloadables()) {
            assertDoesNotThrow(reloadable::reload, reloadable.getClass().getSimpleName() + " reloads its config");
        }
    }
}
