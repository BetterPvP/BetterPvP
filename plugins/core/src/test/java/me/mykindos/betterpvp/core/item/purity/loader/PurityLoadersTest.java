package me.mykindos.betterpvp.core.item.purity.loader;

import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Purity settings are read only once published")
class PurityLoadersTest {

    @Test
    @DisplayName("the seeded defaults are published and read, and an unpublished row is not")
    void onlyPublishedRowsAreRead() {
        final Database database = TestPostgres.create(null, "purity_loaders");
        final DatabasePurityDistributionLoader distributions = new DatabasePurityDistributionLoader(database);
        final DatabasePurityReforgeBiasLoader biases = new DatabasePurityReforgeBiasLoader(database);

        assertEquals(35, distributions.loadDistributions().get("default").getWeight(ItemPurity.MODERATE));
        final Map<ItemPurity, ?> loaded = biases.loadBiases();
        assertEquals(ItemPurity.values().length, loaded.size());
        assertEquals(3.0, biases.loadBiases().get(ItemPurity.PERFECT).getAlpha());

        database.getDslContext().execute("update purity_distributions set published = null");
        database.getDslContext().execute("update purity_reforge_bias set published = null where purity = 'PERFECT'");

        assertTrue(distributions.loadDistributions().isEmpty());
        assertEquals(ItemPurity.values().length - 1, biases.loadBiases().size());
    }

    @Test
    @DisplayName("a published row that can't be read is skipped and the rest still load")
    void anUnreadableRowIsSkipped() {
        final Database database = TestPostgres.create(null, "purity_bad_rows");
        database.getDslContext().execute(
                "update purity_reforge_bias set published = '{\"purity\":\"PERFECT\",\"alpha\":0,\"beta\":1}' "
                        + "where purity = 'PERFECT'");
        database.getDslContext().execute(
                "insert into purity_distributions (name, draft, published) values "
                        + "('broken', '{}', '{\"weights\":{}}')");

        assertEquals(ItemPurity.values().length - 1, new DatabasePurityReforgeBiasLoader(database).loadBiases().size());
        assertEquals(Set.of("default"),
                new DatabasePurityDistributionLoader(database).loadDistributions().keySet());
    }
}
