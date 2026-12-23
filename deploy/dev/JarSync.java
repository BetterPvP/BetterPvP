import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Brings the jars on the box up to the ones built here by sending only the entries that differ. dev.sh runs it as a
 * source file on both machines.
 *
 * <pre>
 * digest JARS              prints "entry JAR DIGEST PATH" for everything in the jars of a folder
 * cut    JARS DIGESTS OUT  writes to OUT the entries of JARS that differ from DIGESTS, for the jars DIGESTS names,
 *                          and prints "JAR PATH" for each
 * join   JARS CUT OUT      writes to OUT the jars of JARS brought up to date with CUT
 * </pre>
 *
 * Digests ignore timestamps, entry order and line endings, so two builds of the same source match, also when one was
 * made on Windows.
 */
public class JarSync {

    // Lists what a cut jar's full version holds, so a join can drop removed entries
    private static final String CONTENTS = "jarsync-contents";

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "digest" -> digest(Path.of(args[1]));
            case "cut" -> cut(Path.of(args[1]), Path.of(args[2]), Path.of(args[3]));
            case "join" -> join(Path.of(args[1]), Path.of(args[2]), Path.of(args[3]));
            default -> throw new IllegalArgumentException(args[0]);
        }
    }

    private static void digest(Path folder) throws Exception {
        for (Path jar : jars(folder)) {
            for (Map.Entry<String, String> entry : digests(read(jar)).entrySet()) {
                System.out.println("entry " + jar.getFileName() + " " + entry.getValue() + " " + entry.getKey());
            }
        }
    }

    private static void cut(Path folder, Path digests, Path out) throws Exception {
        final Map<String, Map<String, String>> running = new LinkedHashMap<>();
        for (String line : Files.readAllLines(digests)) {
            final String[] parts = line.split(" ", 4);
            if (parts[0].equals("entry")) {
                running.computeIfAbsent(parts[1], ignored -> new TreeMap<>()).put(parts[3], parts[2]);
            }
        }
        for (Path jar : jars(folder)) {
            final String name = jar.getFileName().toString();
            final Map<String, byte[]> built = read(jar);
            final Map<String, String> wanted = digests(built);
            if (!running.containsKey(name) || running.get(name).equals(wanted)) {
                continue;
            }
            final Map<String, byte[]> changed = new LinkedHashMap<>();
            changed.put(CONTENTS, String.join("\n", wanted.keySet()).getBytes(StandardCharsets.UTF_8));
            built.forEach((path, bytes) -> {
                if (!wanted.get(path).equals(running.get(name).get(path))) {
                    changed.put(path, bytes);
                    System.out.println(name + " " + path);
                }
            });
            write(out.resolve(name), changed);
        }
    }

    private static void join(Path folder, Path cut, Path out) throws Exception {
        for (Path jar : jars(cut)) {
            final Map<String, byte[]> changed = read(jar);
            final Map<String, byte[]> joined = read(folder.resolve(jar.getFileName()));
            joined.keySet().retainAll(
                    Arrays.asList(new String(changed.remove(CONTENTS), StandardCharsets.UTF_8).split("\n")));
            joined.putAll(changed);
            write(out.resolve(jar.getFileName()), joined);
        }
    }

    private static List<Path> jars(Path folder) throws IOException {
        try (var files = Files.list(folder)) {
            return files.filter(file -> file.toString().endsWith(".jar")).sorted().toList();
        }
    }

    // In the jar's own order, since a manifest has to come first
    private static Map<String, byte[]> read(Path jar) throws IOException {
        final Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(jar))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                if (!entry.isDirectory()) {
                    entries.put(entry.getName(), in.readAllBytes());
                }
            }
        }
        return entries;
    }

    private static void write(Path jar, Map<String, byte[]> entries) throws IOException {
        try (OutputStream file = Files.newOutputStream(jar); ZipOutputStream out = new ZipOutputStream(file)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                out.putNextEntry(new ZipEntry(entry.getKey()));
                out.write(entry.getValue());
            }
        }
    }

    private static Map<String, String> digests(Map<String, byte[]> entries) throws Exception {
        final Map<String, String> digests = new TreeMap<>();
        for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
            byte[] bytes = entry.getValue();
            if (!entry.getKey().endsWith(".class")) {
                bytes = new String(bytes, StandardCharsets.ISO_8859_1).replace("\r", "")
                        .getBytes(StandardCharsets.ISO_8859_1);
            }
            digests.put(entry.getKey(), HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes), 0, 12));
        }
        return digests;
    }
}
