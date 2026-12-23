package me.mykindos.betterpvp.hotswap;

import net.bytebuddy.agent.ByteBuddyAgent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Swaps builds of a small plugin into this JVM. */
class ClassSwapperTest {

    private static final String GREETER = """
            package plugin;
            public class Greeter implements java.util.function.Supplier<String> {
                private int calls;
                public String get() { return %s; }
            }
            """;
    private static final String IDLE = "package plugin; public class Idle { static String word() { return \"%s\"; } }";

    // Jars of a loaded plugin can't be deleted on Windows
    @TempDir(cleanup = CleanupMode.NEVER)
    Path folder;

    private final AtomicInteger builds = new AtomicInteger();
    private final ClassSwapper swapper = new ClassSwapper(ByteBuddyAgent.install());
    private String jarName;
    private URLClassLoader loader;
    private Supplier<String> greeter;

    @BeforeEach
    void loadPlugin() throws Exception {
        // The swapper goes by jar name, and other tests' plugins are still loaded
        jarName = folder.getFileName() + ".jar";
        final Path jar = build(Map.of("Greeter", GREETER.formatted("\"old \" + ++calls"), "Idle", IDLE.formatted("old")));
        loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, null);
        greeter = greeter();
        assertEquals("old 1", greeter.get());
    }

    @AfterEach
    void unloadPlugin() throws IOException {
        loader.close();
    }

    @Test
    void changedMethodRunsOnExistingObjects() throws Exception {
        final String report = swap(Map.of("Greeter", GREETER.formatted("\"new \" + ++calls"), "Idle", IDLE.formatted("old")));

        assertEquals("new 2", greeter.get());
        assertEquals("1 classes changed, 0 added", report);
    }

    @Test
    void swappingBackRestoresTheFirstBuild() throws Exception {
        swap(Map.of("Greeter", GREETER.formatted("\"new \" + ++calls"), "Idle", IDLE.formatted("old")));
        swap(Map.of("Greeter", GREETER.formatted("\"old \" + ++calls"), "Idle", IDLE.formatted("old")));

        assertEquals("old 2", greeter.get());
    }

    @Test
    void swappedCodeUsesNewClassesThatExtendEachOther() throws Exception {
        final String report = swap(Map.of(
                "Greeter", GREETER.formatted("new Alpha().word()"),
                "Idle", IDLE.formatted("old"),
                "Alpha", "package plugin; class Alpha extends Zulu { }",
                "Zulu", "package plugin; class Zulu { String word() { return \"added\"; } }"));

        assertEquals("added", greeter.get());
        assertEquals("1 classes changed, 2 added", report);
    }

    @Test
    void classLoadedAfterTheSwapIsTheNewOne() throws Exception {
        swap(Map.of("Greeter", GREETER.formatted("Idle.word()"), "Idle", IDLE.formatted("new")));

        assertEquals("new", greeter.get());
    }

    @Test
    void addedMethodIsRefusedAndNothingChanges() {
        final SwapException refused = assertThrows(SwapException.class, () -> swap(Map.of(
                "Greeter", GREETER.formatted("extra()").replace("private int calls;",
                        "private int calls; String extra() { return \"new\"; }"),
                "Idle", IDLE.formatted("new"))));

        assertTrue(refused.getMessage().endsWith("changed more: plugin.Greeter"), refused.getMessage());
        assertEquals("old 2", greeter.get());
    }

    @Test
    void refusedSwapLeavesNothingBehindForTheNextOne() throws Exception {
        final SwapException refused = assertThrows(SwapException.class, () -> swap(Map.of(
                "Greeter", GREETER.formatted("extra()").replace("private int calls;",
                        "private int calls; String extra() { return new Alpha().word(); }"),
                "Alpha", "package plugin; class Alpha { String word() { return \"first\"; } }")));
        assertTrue(refused.getMessage().endsWith("changed more: plugin.Greeter"), refused.getMessage());

        final String report = swap(Map.of(
                "Greeter", GREETER.formatted("new Alpha().other()"),
                "Alpha", "package plugin; class Alpha { String other() { return \"second\"; } }"));

        assertEquals("second", greeter.get());
        assertEquals("1 classes changed, 1 added", report);
    }

    @Test
    void addedAnonymousClassIsRefusedByName() {
        final SwapException refused = assertThrows(SwapException.class, () -> swap(Map.of(
                "Greeter", GREETER.formatted("new Object() { public String toString() { return \"new\"; } }.toString()"),
                "Idle", IDLE.formatted("old"))));

        assertTrue(refused.getMessage().endsWith("changed more: plugin.Greeter"), refused.getMessage());
        assertEquals("old 2", greeter.get());
    }

    @Test
    void changedFilesAreReportedOnEverySwap() throws Exception {
        final Map<String, String> sources = Map.of("Greeter", GREETER.formatted("\"new\""), "Idle", IDLE.formatted("old"));
        final Path first = build(sources, "greeting=new");
        final Path second = build(sources, "greeting=new");

        assertEquals("1 classes changed, 0 added. These files need a push: plugin.properties", swapper.swap(List.of(first)));
        assertEquals("0 classes changed, 0 added. These files need a push: plugin.properties", swapper.swap(List.of(second)));
    }

    @Test
    void newPackageIsRefused() {
        final SwapException refused = assertThrows(SwapException.class, () -> swap(Map.of(
                "Greeter", GREETER.formatted("\"new\""),
                "other/Thing", "package plugin.other; public class Thing { }")));

        assertTrue(refused.getMessage().contains("plugin.other.Thing"), refused.getMessage());
        assertEquals("old 2", greeter.get());
    }

    @Test
    void jarNoPluginCameFromIsRefused() throws Exception {
        final Path jar = Files.move(build(Map.of("Idle", IDLE.formatted("new"))), folder.resolve("missing.jar"));

        assertThrows(SwapException.class, () -> swapper.swap(List.of(jar)));
    }

    @Test
    void agentAnswersARequestFolder() throws Exception {
        final Path root = folder.resolve("agent");
        HotSwapAgent.premain(root.toString(), ByteBuddyAgent.install());
        final Path jar = build(Map.of("Greeter", GREETER.formatted("\"new\""), "Idle", IDLE.formatted("old")));

        Files.move(jar.getParent(), root.resolve("request"));
        final Path result = root.resolve("result");
        for (int i = 0; i < 100 && !Files.exists(result); i++) {
            Thread.sleep(100);
        }

        assertEquals("ok: 1 classes changed, 0 added\n", Files.readString(result));
        assertEquals("new", greeter.get());
    }

    private String swap(Map<String, String> sources) throws Exception {
        return swapper.swap(List.of(build(sources)));
    }

    @SuppressWarnings("unchecked")
    private Supplier<String> greeter() throws Exception {
        return (Supplier<String>) loader.loadClass("plugin.Greeter").getConstructor().newInstance();
    }

    private Path build(Map<String, String> sources) throws IOException {
        return build(sources, "greeting=old");
    }

    private Path build(Map<String, String> sources, String properties) throws IOException {
        final Path work = Files.createDirectories(folder.resolve("build" + builds.incrementAndGet()));
        final Path classes = Files.createDirectories(folder.resolve(work.getFileName() + "-classes"));
        final List<String> arguments = new ArrayList<>(List.of("-d", classes.toString()));
        for (Map.Entry<String, String> source : sources.entrySet()) {
            final Path file = classes.resolve("src/" + source.getKey() + ".java");
            Files.createDirectories(file.getParent());
            arguments.add(Files.writeString(file, source.getValue()).toString());
        }
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, arguments.toArray(String[]::new)));
        final Path jar = work.resolve(jarName);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar));
             var files = Files.walk(classes.resolve("plugin"))) {
            out.putNextEntry(new ZipEntry("plugin.properties"));
            out.write(properties.getBytes(StandardCharsets.UTF_8));
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                out.putNextEntry(new ZipEntry(classes.relativize(file).toString().replace('\\', '/')));
                out.write(Files.readAllBytes(file));
            }
        }
        return jar;
    }
}
