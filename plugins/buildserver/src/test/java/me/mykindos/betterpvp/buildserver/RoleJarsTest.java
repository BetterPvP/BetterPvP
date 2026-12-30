package me.mykindos.betterpvp.buildserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reads docker/server/roles.json, which lists the jars each role leaves out of the image's. */
@DisplayName("Which plugins the server roles run")
class RoleJarsTest {

    private static final Path ROOT = Path.of(System.getProperty("repo.root"));

    @Test
    @DisplayName("the build server runs its own plugin and the building ones, and none of our game plugins")
    void buildServer() throws IOException {
        assertEquals(Set.of("buildserver", "fastasyncvoxelsniper", "fastasyncworldedit", "golem", "luckperms",
                "viaversion"), jarsOf("build"));
    }

    @Test
    @DisplayName("no other role runs the build server's plugin or LuckPerms")
    void otherRoles() throws IOException {
        for (String role : roles().keySet()) {
            if (!role.equals("build")) {
                final Set<String> jars = jarsOf(role);
                assertTrue(!jars.contains("buildserver") && !jars.contains("luckperms"), role + " runs " + jars);
                assertTrue(jars.contains("core"), role + " runs " + jars);
            }
        }
    }

    @Test
    @DisplayName("only the build server and role all, which runs everything, have VoxelSniper")
    void voxelSniper() throws IOException {
        for (String role : roles().keySet()) {
            assertEquals(role.equals("build") || role.equals("all"), jarsOf(role).contains("fastasyncvoxelsniper"), role);
        }
    }

    @Test
    @DisplayName("only role all, which runs everything, has the plugins nothing of ours uses")
    void unusedPlugins() throws IOException {
        for (String role : roles().keySet()) {
            for (String unused : List.of("apollo", "protocollib", "simplevoicechat")) {
                assertEquals(role.equals("all"), jarsOf(role).contains(unused), role + " " + unused);
            }
        }
    }

    @Test
    @DisplayName("every role runs Golem")
    void golemRunsEverywhere() throws IOException {
        for (String role : roles().keySet()) {
            final Set<String> jars = jarsOf(role);
            assertTrue(jars.contains("golem"), role + " runs " + jars);
        }
    }

    @Test
    @DisplayName("the image's Golem jar is pinned for the API version that our plugins are compiled against")
    void golem() throws IOException {
        final Matcher version = Pattern.compile("\"golem-api\"\\)\\.version\\(\"([^\"]+)\"\\)")
                .matcher(Files.readString(ROOT.resolve("settings.gradle.kts")));
        assertTrue(version.find());
        for (JsonElement plugin : read("docker/server/plugins.json").getAsJsonArray("plugins")) {
            final JsonObject entry = plugin.getAsJsonObject();
            if (entry.get("name").getAsString().equals("Golem")) {
                assertEquals(version.group(1), entry.get("api").getAsString());
                return;
            }
        }
        fail("plugins.json has no Golem");
    }

    private static Set<String> jarsOf(String role) throws IOException {
        final Set<String> jars = new TreeSet<>();
        for (JsonElement plugin : read("docker/server/plugins.json").getAsJsonArray("plugins")) {
            final JsonObject entry = plugin.getAsJsonObject();
            keep(role, entry.get("file").getAsString(), entry.get("name").getAsString(), jars);
        }
        // Our own jars are the modules build.gradle.kts copies into build/clans. stage.sh skips compatability.
        final String build = Files.readString(ROOT.resolve("build.gradle.kts"));
        final Matcher modules = Pattern.compile("\":(?:private:)?(\\w+)\"")
                .matcher(build.substring(build.indexOf("\"clans\" to setOf("), build.indexOf("\"champions\" to setOf(")));
        while (modules.find()) {
            if (!modules.group(1).equals("compatability")) {
                keep(role, modules.group(1) + ".jar", modules.group(1), jars);
            }
        }
        return jars;
    }

    /** Matches the way the image's entrypoint does, which ignores case. */
    private static void keep(String role, String file, String name, Set<String> jars) throws IOException {
        for (JsonElement glob : roles().getAsJsonArray(role)) {
            if (FileSystems.getDefault().getPathMatcher("glob:" + glob.getAsString().toLowerCase(Locale.ROOT))
                    .matches(Path.of(file.toLowerCase(Locale.ROOT)))) {
                return;
            }
        }
        jars.add(name.toLowerCase(Locale.ROOT));
    }

    private static JsonObject roles() throws IOException {
        return read("docker/server/roles.json");
    }

    private static JsonObject read(String file) throws IOException {
        return JsonParser.parseString(Files.readString(ROOT.resolve(file))).getAsJsonObject();
    }
}
