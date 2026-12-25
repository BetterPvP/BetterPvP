package me.mykindos.betterpvp.hotswap;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** What a plugin's jar holds: its classes by name and its other files by path. */
final class PluginJar {

    private static final String SUFFIX = ".class";

    final Map<String, byte[]> classes = new HashMap<>();
    final Map<String, String> files = new HashMap<>();
    /** The bytes a swapped class had when its static initializer ran, which a swap doesn't run again. */
    final Map<String, byte[]> initialized = new HashMap<>();

    static PluginJar read(Path jar) throws IOException {
        final PluginJar read = new PluginJar();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(jar))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                read.add(entry.getName(), in.readAllBytes());
            }
        }
        return read;
    }

    // The last copy of a duplicated entry wins, as it does for a class loader
    private void add(String path, byte[] bytes) {
        if (path.startsWith("META-INF/") || path.endsWith("/")) {
            return;
        }
        if (path.endsWith(SUFFIX)) {
            classes.put(path.substring(0, path.length() - SUFFIX.length()).replace('/', '.'), bytes);
        } else {
            // A jar built on Windows has CRLF text files where CI's has LF
            files.put(path, new String(bytes, StandardCharsets.ISO_8859_1).replace("\r", ""));
        }
    }
}
