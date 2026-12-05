package me.mykindos.betterpvp.core.database.connection;

import lombok.CustomLog;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationVersion;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies each module's Flyway migrations at startup, and skips Flyway for a module whose history table already has
 * every migration the module ships. The first module to migrate reads every module's history in one query, so a boot
 * against an up-to-date database costs one round trip rather than a Flyway run per module.
 * <p>
 * A module's migrations are listed in {@code <folder>-migrations/versions.list}, which the build writes. A module
 * without one, such as a jar built before the list existed, always runs Flyway.
 */
@CustomLog
public class SchemaMigrator {

    /**
     * Every history table in the schema Flyway uses, with its successful rows as {@code type:version} in the order they
     * were applied. {@code query_to_xml} is what lets one statement read tables it only finds in the catalogue.
     */
    private static final String HISTORY_QUERY = """
            SELECT c.relname, query_to_xml(format('SELECT string_agg(type || '':'' || version, '','' ORDER BY installed_rank) AS v \
            FROM %I.%I WHERE success AND version IS NOT NULL', n.nspname, c.relname), false, true, '')::text
            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE c.relkind IN ('r', 'p') AND c.relname LIKE '%\\_schema\\_history' AND n.nspname = current_schema()
            """;
    private static final Pattern ROWS = Pattern.compile("<v>([^<]*)</v>");

    private final DataSource dataSource;
    private final Set<String> migrated = new HashSet<>();
    private Map<String, History> histories;

    public SchemaMigrator(@NotNull DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Brings the module's tables up to date. A module already migrated during this boot is not checked again.
     *
     * @param location the Flyway location, such as {@code classpath:clans-migrations/postgres/}
     * @param name     the module's name, which prefixes its {@code _schema_history} table
     */
    public synchronized void migrate(@NotNull ClassLoader classLoader, @NotNull String location, @NotNull String name) {
        final String table = name + "_schema_history";
        if (!migrated.add(table + " " + location)) {
            return;
        }

        final SortedSet<MigrationVersion> shipped = shippedVersions(classLoader, location);
        final History history = shipped == null ? null : histories().get(table);
        if (history != null && history.hasAll(shipped)) {
            log.info("{} schema is up to date with its {} migrations, so Flyway is skipped", name, shipped.size()).submit();
            return;
        }

        runFlyway(classLoader, location, table);
    }

    private void runFlyway(ClassLoader classLoader, String location, String table) {
        final Flyway flyway = Flyway.configure(classLoader)
                .table(table)
                .dataSource(dataSource)
                .locations(location)
                .baselineOnMigrate(true)
                .validateOnMigrate(false)
                // A migration merged after one with a higher version still applies, rather than being skipped
                .outOfOrder(true)
                // Flyway otherwise holds its lock in an open transaction, which CREATE INDEX CONCURRENTLY waits on forever
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                .load();

        try {
            flyway.migrate();
        } catch (FlywayException ex) {
            final String failed = Arrays.stream(flyway.info().all())
                    .filter(info -> info.getState().isFailed())
                    .map(MigrationInfo::getScript)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse(null);
            if (failed == null) {
                throw ex;
            }

            // Repairing on every boot would also rewrite the checksums of edited migrations, which should be noticed
            log.error("{} records failed migrations ({}). Removing them with Flyway repair and migrating again",
                    table, failed, ex).submit();
            flyway.repair();
            flyway.migrate();
        }
    }

    private Map<String, History> histories() {
        if (histories == null) {
            histories = new HashMap<>();
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(HISTORY_QUERY)) {
                while (result.next()) {
                    histories.put(result.getString(1), History.parse(result.getString(2)));
                }
            } catch (SQLException ex) {
                // Flyway then runs for every module, as it did before this check existed
                log.warn("Could not read the schema history, so every module runs Flyway", ex).submit();
            }
        }
        return histories;
    }

    /** The versions of the migrations under {@code location}, or null when the module ships no list of them. */
    static @Nullable SortedSet<MigrationVersion> shippedVersions(ClassLoader classLoader, String location) {
        if (!location.startsWith("classpath:")) {
            return null;
        }

        final String path = location.substring("classpath:".length()).replaceAll("^/+|/+$", "");
        final int slash = path.indexOf('/');
        final String folder = slash < 0 ? path : path.substring(0, slash);
        final String prefix = slash < 0 ? "" : path.substring(slash + 1) + "/";
        try (InputStream in = classLoader.getResourceAsStream(folder + "/versions.list")) {
            if (in == null) {
                return null;
            }

            final SortedSet<MigrationVersion> versions = new TreeSet<>();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                final String file = line.strip();
                if (file.startsWith(prefix)) {
                    final String name = file.substring(file.lastIndexOf('/') + 1);
                    versions.add(MigrationVersion.fromVersion(name.substring(1, name.indexOf("__"))));
                }
            }
            // An empty list can't tell an up-to-date module from a misread one, so Flyway decides
            return versions.isEmpty() ? null : versions;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** The successful rows of one history table. */
    private record History(SortedSet<MigrationVersion> applied, @Nullable MigrationVersion baseline) {

        static History parse(@Nullable String xml) {
            final SortedSet<MigrationVersion> applied = new TreeSet<>();
            MigrationVersion baseline = null;
            final Matcher rows = xml == null ? null : ROWS.matcher(xml);
            if (rows != null && rows.find()) {
                for (String row : rows.group(1).split(",")) {
                    final String type = row.substring(0, row.indexOf(':'));
                    final MigrationVersion version = MigrationVersion.fromVersion(row.substring(type.length() + 1));
                    switch (type) {
                        // Repair marks a migration whose file had gone as deleted, so it counts as not applied
                        case "DELETE" -> applied.remove(version);
                        case "BASELINE" -> baseline = baseline == null || version.compareTo(baseline) > 0 ? version : baseline;
                        default -> applied.add(version);
                    }
                }
            }
            return new History(applied, baseline);
        }

        /** Whether Flyway would find nothing to apply: every version is applied, or at or below the baseline. */
        boolean hasAll(SortedSet<MigrationVersion> shipped) {
            return shipped.stream().allMatch(version -> applied.contains(version)
                    || (baseline != null && version.compareTo(baseline) <= 0));
        }
    }
}
