package me.mykindos.betterpvp.core.database.connection;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.ConnectionData;

import javax.sql.DataSource;

@Singleton
@CustomLog
public class PostgresDatabaseConnection implements IDatabaseConnection {

    private final Core core;
    private ConnectionData dataSource;
    private final SchemaMigrator migrator;

    @Inject
    public PostgresDatabaseConnection(Core core) {
        this.core = core;
        configureHikari("core.database.global");
        migrator = new SchemaMigrator(dataSource.getDataSource());
        // Core's migrations run here, once per boot, so the schema exists before any service built after this one
        // (PropertyMapper, for one) queries it
        runDatabaseMigrations(getClass().getClassLoader(), "classpath:core-migrations/postgres/", "global");
    }

    private void configureHikari(String configPath) {

        HikariConfig hikariConfig = new HikariConfig();

        var sqlServer = core.getConfig().getString(configPath + ".ip", "127.0.0.1");
        var sqlUsername = core.getConfig().getString(configPath + ".username");
        var sqlPassword = core.getConfig().getString(configPath + ".password");
        var sqlDatabaseName = core.getConfig().getString(configPath + ".databaseName");
        var maxPoolSize = core.getConfig().getInt(configPath + ".maxPoolSize");
        var parameters = core.getConfig().getString(configPath + ".parameters", "");

        hikariConfig.setDriverClassName("org.postgresql.Driver");
        hikariConfig.setJdbcUrl("jdbc:postgresql://" + sqlServer + "/" + sqlDatabaseName
                + (parameters.isBlank() ? "" : "?" + parameters));
        hikariConfig.setPoolName(Core.getCurrentRealm().getServer().getName());
        hikariConfig.setUsername(sqlUsername);
        hikariConfig.setPassword(sqlPassword);
        hikariConfig.setMaximumPoolSize(maxPoolSize);
        hikariConfig.setConnectionTimeout(10000);
        hikariConfig.addDataSourceProperty("prepareThreshold", "3");
        hikariConfig.addDataSourceProperty("preparedStatementCacheQueries", "250");
        hikariConfig.addDataSourceProperty("preparedStatementCacheSizeMiB", "5");

        ConnectionData connectionData = new ConnectionData(hikariConfig, new HikariDataSource(hikariConfig));
        dataSource = connectionData;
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
        return dataSource.getDataSource();
    }

}
