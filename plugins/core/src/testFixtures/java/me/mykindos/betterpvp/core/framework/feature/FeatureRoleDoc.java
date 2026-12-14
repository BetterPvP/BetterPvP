package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Keeps one plugin's section of {@code docs/features-by-role.md} in step with where its features run. Running the
 * tests with {@code -PupdateFeatureDocs} rewrites the section instead of checking it.
 */
public final class FeatureRoleDoc {

    private FeatureRoleDoc() {
    }

    public static void assertCurrent(@NotNull String plugin, @NotNull Collection<Class<?>> features) {
        final String start = "<!-- " + plugin.toLowerCase(Locale.ROOT) + " -->\n";
        final String end = "<!-- /" + plugin.toLowerCase(Locale.ROOT) + " -->";
        final String wanted = section(plugin, features);

        // Gradle names the doc, wherever the module's folder is, and every plugin's tests may rewrite their own section
        // at once
        try (FileChannel channel = FileChannel.open(Path.of(System.getProperty("featureDocs.file")),
                StandardOpenOption.READ, StandardOpenOption.WRITE);
             FileLock ignored = channel.lock()) {
            final ByteBuffer bytes = ByteBuffer.allocate((int) channel.size());
            channel.read(bytes, 0);
            final String doc = new String(bytes.array(), StandardCharsets.UTF_8).replace("\r\n", "\n");

            final int from = doc.indexOf(start);
            final int to = doc.indexOf(end);
            final String current = from < 0 || to < from ? null : doc.substring(from + start.length(), to);

            if (Boolean.getBoolean("featureDocs.update")) {
                final String updated = current == null
                        ? doc.stripTrailing() + "\n\n" + start + wanted + end + "\n"
                        : doc.substring(0, from + start.length()) + wanted + doc.substring(to);
                channel.truncate(0);
                channel.write(ByteBuffer.wrap(updated.getBytes(StandardCharsets.UTF_8)), 0);
                return;
            }

            assertEquals(wanted, current, "docs/features-by-role.md is out of date for " + plugin
                    + ". Run ./gradlew test -PupdateFeatureDocs to rewrite it.");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String section(String plugin, Collection<Class<?>> features) {
        final List<ServerRole> roles = Arrays.stream(ServerRole.values()).filter(role -> role != ServerRole.ALL).toList();
        final StringBuilder table = new StringBuilder("## ").append(plugin).append("\n\n| Feature |");
        roles.forEach(role -> table.append(' ').append(role.getId()).append(" |"));
        table.append(" Needs |\n|---|");
        roles.forEach(role -> table.append(":-:|"));
        table.append("---|\n");

        for (Class<?> feature : features.stream().sorted(Comparator.comparing(Class::getSimpleName)).toList()) {
            table.append("| ").append(feature.getSimpleName())
                    .append(new RoleGate(ServerRole.ALL).allows(feature) ? "" : " (not on all)").append(" |");
            for (ServerRole role : roles) {
                table.append(new RoleGate(role).allows(feature) ? " ✓ |" : "  |");
            }
            final String needs = Arrays.stream(feature.getAnnotationsByType(PluginAdapter.class))
                    .map(PluginAdapter::value).collect(Collectors.joining(", "));
            table.append(' ').append(needs).append(needs.isEmpty() ? "|" : " |").append('\n');
        }
        return table.toString();
    }

}
