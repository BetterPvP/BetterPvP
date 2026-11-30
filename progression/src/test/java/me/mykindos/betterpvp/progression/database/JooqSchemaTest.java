package me.mykindos.betterpvp.progression.database;

import me.mykindos.betterpvp.progression.database.jooq.Public;
import me.mykindos.betterpvp.core.framework.feature.JooqSchemaCheck;
import org.junit.jupiter.api.Test;

/** The checked-in jOOQ classes have every table and column the migrations create, and nothing they do not. */
class JooqSchemaTest {

    @Test
    void theJooqClassesMatchTheMigrations() {
        JooqSchemaCheck.assertMatches("progression", Public.PUBLIC);
    }
}
