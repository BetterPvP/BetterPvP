package me.mykindos.betterpvp.core.framework.feature;

import org.jetbrains.annotations.NotNull;
import org.jooq.Field;
import org.jooq.Schema;
import org.jooq.Table;
import org.jooq.TableOptions;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.fail;

/**
 * Compares a module's checked-in jOOQ classes with the tables its Flyway migrations create.
 * <p>
 * It fails on what breaks silently: a column the migrations create that the classes lack, a column the classes have
 * that no migration creates, and classes for a table no migration creates.
 * <p>
 * The classes are generated from a developer's database and committed, so nothing else ties them to the migrations. A
 * migration that adds a column the classes never got compiles and passes every test, and the column is then silently
 * missing from every read and write that goes through jOOQ.
 */
public final class JooqSchemaCheck {

    /** Partitions, which the jOOQ generator leaves out on purpose. */
    private static final Pattern PARTITION = Pattern.compile(".*_\\d+|.*_\\d+_\\d+");
    private static Set<String> coreTables;

    private JooqSchemaCheck() {
    }

    /**
     * Fails, naming every difference and how to fix it, unless every table in {@code schema} exists with exactly the
     * columns that core's migrations and then {@code module}'s create.
     *
     * @param module the module name, as in {@code <module>-migrations} and {@code :<module>:generateJooq}
     * @param schema the module's generated {@code Public.PUBLIC}
     */
    public static void assertMatches(@NotNull String module, @NotNull Schema schema) {
        final boolean core = module.equals("core");
        final DataSource database = core
                ? TestPostgres.migrated(null, "global")
                : TestPostgres.migrated("classpath:" + module + "-migrations/postgres/", module);

        final Map<String, Set<String>> migrated = columns(database, false);
        final Map<String, Set<String>> views = columns(database, true);
        final Set<String> owned = new TreeSet<>(migrated.keySet());
        if (!core) {
            owned.removeAll(coreTables());
        }

        final List<String> problems = new ArrayList<>();
        final Set<String> generated = new TreeSet<>();
        for (Table<?> table : schema.getTables()) {
            final TableOptions.TableType type = table.getTableType();
            if (type != TableOptions.TableType.TABLE && type != TableOptions.TableType.VIEW) {
                continue;
            }
            final String name = table.getName();
            generated.add(name);
            final Set<String> stored = migrated.getOrDefault(name, views.get(name));
            if (stored == null) {
                problems.add("table " + name + " has jOOQ classes, but no migration creates it");
                continue;
            }
            final Set<String> fields = new TreeSet<>();
            for (Field<?> field : table.fields()) {
                fields.add(field.getName().toLowerCase(Locale.ROOT));
            }
            for (String column : stored) {
                if (!fields.contains(column)) {
                    problems.add(name + "." + column + " is created by the migrations, but the jOOQ classes do not have it");
                }
            }
            for (String field : fields) {
                if (!stored.contains(field)) {
                    problems.add(name + "." + field + " is in the jOOQ classes, but the migrations do not create it");
                }
            }
        }
        // A table without classes is only read with plain SQL, or code that wants it fails to compile, so it is listed
        // for whoever regenerates next rather than failing the build.
        final List<String> ungenerated = owned.stream().filter(table -> !generated.contains(table)).toList();
        if (!ungenerated.isEmpty()) {
            System.out.println("Tables of " + module + " with no jOOQ classes: " + String.join(", ", ungenerated));
        }

        if (!problems.isEmpty()) {
            fail("The jOOQ classes of " + module + " do not match its migrations:\n  - "
                    + String.join("\n  - ", problems)
                    + "\nRegenerate jOOQ for " + module + ": apply the migrations to the dev database on localhost:5002,"
                    + " then run ./gradlew :" + module + ":generateJooq and commit what it writes.");
        }
    }

    private static synchronized Set<String> coreTables() {
        if (coreTables == null) {
            coreTables = columns(TestPostgres.migrated(null, "global"), false).keySet();
        }
        return coreTables;
    }

    /** Each table's or view's columns in the public schema, without Flyway's history tables or partitions. */
    private static Map<String, Set<String>> columns(DataSource database, boolean views) {
        final Map<String, Set<String>> tables = new TreeMap<>();
        final String sql = """
                SELECT c.table_name, c.column_name FROM information_schema.columns c
                JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name
                WHERE c.table_schema = 'public' AND t.table_type = '%s'""".formatted(views ? "VIEW" : "BASE TABLE");
        try (Connection connection = database.getConnection(); Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                final String table = result.getString(1);
                if (table.endsWith("_schema_history") || PARTITION.matcher(table).matches()) {
                    continue;
                }
                tables.computeIfAbsent(table, ignored -> new TreeSet<>()).add(result.getString(2));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read the migrated schema", e);
        }
        return tables;
    }
}
