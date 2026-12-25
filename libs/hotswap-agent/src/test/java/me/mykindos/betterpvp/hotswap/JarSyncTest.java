package me.mykindos.betterpvp.hotswap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs deploy/dev/JarSync.java the way deploy/dev.sh does: digest on the box, cut here, join on the box. */
class JarSyncTest {

    @TempDir
    Path folder;

    private Path box;
    private Path built;
    private Path cut;
    private Path joined;

    @BeforeEach
    void folders() throws IOException {
        box = Files.createDirectory(folder.resolve("box"));
        built = Files.createDirectory(folder.resolve("built"));
        cut = Files.createDirectory(folder.resolve("cut"));
        joined = Files.createDirectory(folder.resolve("joined"));
    }

    @Test
    void joinedJarMatchesTheBuiltOne() throws Exception {
        write(box.resolve("core.jar"), Map.of("A.class", "a", "Gone.class", "gone", "B.class", "old"));
        final Map<String, String> wanted = Map.of("A.class", "a", "B.class", "new", "C.class", "added");
        write(built.resolve("core.jar"), wanted);

        assertEquals(List.of("core.jar B.class", "core.jar C.class"), sync());
        assertEquals(wanted, read(joined.resolve("core.jar")));
    }

    @Test
    void removedEntryAloneIsAChange() throws Exception {
        write(box.resolve("core.jar"), Map.of("A.class", "a", "Gone.class", "gone"));
        write(built.resolve("core.jar"), Map.of("A.class", "a"));

        assertEquals(List.of(), sync());
        assertEquals(Map.of("A.class", "a"), read(joined.resolve("core.jar")));
    }

    @Test
    void lineEndingsAndJarsTheRoleDoesNotRunAreLeftOut() throws Exception {
        write(box.resolve("core.jar"), Map.of("en.properties", "a=1\nb=2\n"));
        write(built.resolve("core.jar"), Map.of("en.properties", "a=1\r\nb=2\r\n"));
        write(built.resolve("clans.jar"), Map.of("A.class", "a"));

        assertEquals(List.of(), sync());
        try (Stream<Path> jars = Files.list(joined)) {
            assertEquals(0, jars.count());
        }
    }

    @Test
    void joinedJarKeepsItsFolders() throws Exception {
        write(box.resolve("core.jar"), Map.of("configs/", "", "configs/world/", "", "configs/world/sites.yml", "a"));
        write(built.resolve("core.jar"), Map.of("configs/", "", "configs/world/", "", "configs/world/sites.yml", "b"));

        assertEquals(List.of("core.jar configs/world/sites.yml"), sync());
        // Plugins find their default configs through these entries
        try (JarFile jar = new JarFile(joined.resolve("core.jar").toFile())) {
            assertEquals(List.of("configs/", "configs/world/", "configs/world/sites.yml"),
                    jar.stream().map(ZipEntry::getName).sorted().toList());
        }
    }

    // The entries that were sent
    private List<String> sync() throws Exception {
        final Path digests = Files.write(folder.resolve("digests"), run("digest", box));
        final List<String> sent = run("cut", built, digests, cut);
        run("join", box, cut, joined);
        return sent.stream().sorted().toList();
    }

    private static List<String> run(String command, Path... paths) throws Exception {
        final List<String> line = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "../../deploy/dev/JarSync.java", command));
        Stream.of(paths).map(Path::toString).forEach(line::add);
        final Process process = new ProcessBuilder(line).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        final List<String> output = process.inputReader().readAllLines();
        assertEquals(0, process.waitFor(), command);
        return output;
    }

    private static void write(Path jar, Map<String, String> entries) throws IOException {
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                out.putNextEntry(new ZipEntry(entry.getKey()));
                out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private static Map<String, String> read(Path jar) throws IOException {
        final Map<String, String> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(jar))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                entries.put(entry.getName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return entries;
    }
}
