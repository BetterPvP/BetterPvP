package me.mykindos.betterpvp.core.database.connection;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.database.DatabaseConfig;

import javax.sql.DataSource;

@Singleton
@CustomLog
public class PostgresDatabaseConnection implements IDatabaseConnection {

    private final HikariDataSource dataSource;
    private final SchemaMigrator migrator;

    @Inject
    public PostgresDatabaseConnection(TypedConfig<DatabaseConfig> config) {
        dataSource = new HikariDataSource(config.get().hikari(Core.getCurrentRealm().getServer().getName()));
        migrator = new SchemaMigrator(dataSource);
        // Core's migrations run here, once per boot, so the schema exists before any service built after this one
        // (PropertyMapper, for one) queries it
        runDatabaseMigrations(getClass().getClassLoader(), "classpath:core-migrations/postgres/", "global");
    }

    @Override
    public void runDatabaseMigrations(ClassLoader classLoader, String location, String name) {

        try {
            migrator.migrate(classLoader, location, name);
        } catch (Exception ex) {
            log.error("Could not migrate the {} schema. Check the Postgres connection in the core plugin config.", name, ex).submit();
        }

    }

    @Override
    public DataSource getDataSource() {
        return dataSource;
    }

}
