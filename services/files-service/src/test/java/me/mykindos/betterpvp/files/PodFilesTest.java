package me.mykindos.betterpvp.files;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PodFilesTest {

    @Test
    void normalizesPathsFromThePage() {
        assertEquals("/", PodFiles.normalize(""));
        assertEquals("/", PodFiles.normalize("/../.."));
        assertEquals("/data/logs", PodFiles.normalize("data//./logs/"));
        assertEquals("/etc", PodFiles.normalize("/data/../../etc"));
        assertEquals("/data", PodFiles.parent("/data/logs"));
        assertEquals("/", PodFiles.parent("/data"));
        assertEquals("logs", PodFiles.name("/data/logs/"));
    }

    /** What each command was given, with no real container behind it. */
    @Nested
    class Commands {

        private final List<List<String>> commands = new ArrayList<>();
        private String printed = "";
        private boolean fails;
        private final PodFiles files = new PodFiles((pod, container, command, stdin, stdout) -> {
            commands.add(command);
            if (fails) {
                throw new PodExec.ExecException("No such file or directory");
            }
            stdout.write(printed.getBytes(StandardCharsets.UTF_8));
        });

        @Test
        void listsFoldersFirstWithSizeAndTime() throws IOException {
            printed = "regular file|12|1700000000|/data/b.log\n"
                    + "directory|4096|1700000001|/data//plugins\n"
                    + "symbolic link|9|1700000002|/data/a\n"
                    + "regular file|5|17|/data/broken\nname\n";

            final List<PodFiles.Entry> entries = files.list("spawn-1", "minecraft-server", "/data");

            assertEquals(List.of(new PodFiles.Entry("plugins", true, false, 4096, 1700000001),
                    new PodFiles.Entry("a", false, true, 9, 1700000002),
                    new PodFiles.Entry("b.log", false, false, 12, 1700000000),
                    new PodFiles.Entry("broken", false, false, 5, 17)), entries);
            assertEquals("/data/", commands.getFirst().get(1));
        }

        @Test
        void passesANameAsOneArgumentWithoutAShell() throws IOException {
            final String sneaky = "/data/$(touch pwned); rm -rf / `id`";
            files.download("p", "c", sneaky, OutputStream.nullOutputStream());
            files.archive("p", "c", "/data/-rf", OutputStream.nullOutputStream());

            assertEquals(List.of("cat", sneaky), commands.get(0));
            assertEquals(List.of("tar", "czf", "-", "-C", "/data", "./-rf"), commands.get(1));
            assertTrue(commands.stream().noneMatch(command -> command.getFirst().endsWith("sh")));
        }

        @Test
        void refusesNamesThatLeaveTheFolder() {
            for (String name : List.of("", ".", "..", "../etc/passwd", "a/b")) {
                assertThrows(IllegalArgumentException.class, () -> files.upload("p", "c", "/data", name,
                        InputStream.nullInputStream()));
            }
            assertTrue(commands.isEmpty());
        }

        @Test
        void refusesToReplaceAFile() {
            // ln refuses the taken name, and the file found there is reported as existing
            final PodFiles taken = new PodFiles((pod, container, command, stdin, stdout) -> {
                commands.add(command);
                if (command.getFirst().equals("ln")) {
                    throw new PodExec.ExecException("File exists");
                }
            });
            assertThrows(PodFiles.FileExists.class, () -> taken.upload("p", "c", "/data", "camp.polar",
                    InputStream.nullInputStream()));
            assertEquals(List.of("dd", "ln", "stat", "rm"), commands.stream().map(List::getFirst).toList());
        }

        @Test
        void writesANewFileWithDdThenLinksItIntoPlace() throws IOException {
            final List<List<String>> seen = new ArrayList<>();
            final PodFiles fresh = new PodFiles((pod, container, command, stdin, stdout) -> seen.add(command));
            fresh.upload("p", "c", "/data/templates", "camp.polar", InputStream.nullInputStream());
            assertEquals(List.of("dd", "ln", "rm"), seen.stream().map(List::getFirst).toList());
            assertEquals("/data/templates/camp.polar", seen.get(1).getLast());
        }

        @Test
        void aFailureCarriesWhatTheCommandPrinted() {
            fails = true;
            final IOException failure = assertThrows(PodExec.ExecException.class,
                    () -> files.list("p", "c", "/nope"));
            assertEquals("No such file or directory", failure.getMessage());
        }
    }

    /** The real tools, run on this machine as the API would run them in a container. */
    @Nested
    @EnabledOnOs(OS.LINUX)
    class RealTools {

        @TempDir
        Path folder;
        private final LocalExec exec = new LocalExec();
        private final PodFiles files = new PodFiles(exec);
        private final byte[] world = new byte[300_000];

        @BeforeEach
        void write() throws IOException {
            new Random(7).nextBytes(world);
            Files.createDirectories(folder.resolve("worlds"));
            Files.write(folder.resolve("worlds/camp.polar"), world);
            Files.writeString(folder.resolve("latest.log"), "line 1\nline 2\n");
        }

        @Test
        void listsAFolder() throws IOException {
            final List<PodFiles.Entry> entries = files.list("p", "c", folder.toString());
            assertEquals(List.of("worlds", "latest.log"), entries.stream().map(PodFiles.Entry::name).toList());
            assertTrue(entries.getFirst().directory());
            assertEquals(14, entries.get(1).size());
            assertTrue(entries.get(1).modifiedSeconds() > 1_600_000_000L);
        }

        @Test
        void downloadsAFileByteForByte() throws IOException {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            files.download("p", "c", folder + "/worlds/camp.polar", out);
            assertArrayEquals(world, out.toByteArray());
        }

        @Test
        void downloadsAFolderAsAGzippedTar() throws IOException {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            files.archive("p", "c", folder + "/worlds", out);
            final byte[] tar = new GZIPInputStream(new ByteArrayInputStream(out.toByteArray())).readAllBytes();
            // A tar entry's name is the first 100 bytes of its header.
            final String names = new String(tar, 0, Math.min(tar.length, 2048), StandardCharsets.ISO_8859_1);
            assertTrue(names.contains("./worlds/"), names);
        }

        @Test
        void uploadsAFileByteForByte() throws IOException {
            files.upload("p", "c", folder.toString(), "upload.polar", new ByteArrayInputStream(world));
            assertArrayEquals(world, Files.readAllBytes(folder.resolve("upload.polar")));
            assertThrows(PodFiles.FileExists.class, () -> files.upload("p", "c", folder.toString(),
                    "upload.polar", new ByteArrayInputStream(world)));
        }

        @Test
        void aMissingFolderFails() {
            assertThrows(PodExec.ExecException.class, () -> files.list("p", "c", folder + "/missing"));
            assertFalse(Files.exists(folder.resolve("pwned")));
        }
    }
}
