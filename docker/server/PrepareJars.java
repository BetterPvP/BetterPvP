import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.bukkit.craftbukkit.util.ApiVersion;
import org.bukkit.craftbukkit.util.Commodore;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.JSRInlinerAdapter;

/**
 * Does work on the image's jars that a server would otherwise do at every start.
 * <pre>java -cp &lt;Paper's classpath&gt; PrepareJars.java &lt;Paper folder&gt; &lt;plugins folder&gt;</pre>
 *
 * <ul>
 *     <li>Java's startup cache can't hold a class from before Java 6, nor any class that builds on one. Such classes in
 *     Paper's libraries become Java 8 classes.</li>
 *     <li>Nor can it hold a class from a signed jar, so the signatures go.</li>
 *     <li>Paper rewrites every class of a Bukkit plugin that uses an old API, each time it loads. That is done here, and
 *     servers run with {@code paper.disableOldApiSupport}.</li>
 * </ul>
 */
public final class PrepareJars {

    private static final Pattern NAME = Pattern.compile("(?m)^name: *['\"]?([\\w.-]+)");
    private static final Pattern SIGNATURE = Pattern.compile("META-INF/[^/]+\\.(SF|RSA|DSA|EC)");
    private static final Pattern API_VERSION = Pattern.compile("(?m)^api-version: *['\"]?([0-9.]+)");

    public static void main(String[] args) throws IOException {
        for (Path jar : jarsIn(Path.of(args[0]))) {
            prepareLibrary(jar);
        }
        for (Path jar : jarsIn(Path.of(args[1]))) {
            preparePlugin(jar);
        }
    }

    private static List<Path> jarsIn(Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(file -> file.toString().endsWith(".jar")).sorted().toList();
        }
    }

    private static void prepareLibrary(Path jar) throws IOException {
        final Map<String, byte[]> entries = read(jar);
        final int raised = raiseOldClasses(jar, entries);
        final boolean signed = removeSignature(entries);
        if (raised > 0 || signed) {
            write(jar, entries);
            System.out.println(jar.getFileName() + ": " + raised + " old classes raised to Java 8" + (signed ? ", signature removed" : ""));
        }
    }

    private static boolean removeSignature(Map<String, byte[]> entries) throws IOException {
        if (!entries.keySet().removeIf(name -> SIGNATURE.matcher(name).matches())) {
            return false;
        }
        // Java takes a class for signed when the manifest has a digest of it
        final Manifest manifest = new Manifest(new ByteArrayInputStream(entries.get(JarFile.MANIFEST_NAME)));
        manifest.getEntries().values().removeIf(attributes -> {
            attributes.keySet().removeIf(name -> name.toString().endsWith("-Digest"));
            return attributes.isEmpty();
        });
        final ByteArrayOutputStream written = new ByteArrayOutputStream();
        manifest.write(written);
        entries.put(JarFile.MANIFEST_NAME, written.toByteArray());
        return true;
    }

    private static int raiseOldClasses(Path jar, Map<String, byte[]> entries) throws IOException {
        int raised = 0;
        try (URLClassLoader loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, PrepareJars.class.getClassLoader())) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                if (entry.getKey().endsWith(".class") && new ClassReader(entry.getValue()).readUnsignedShort(6) < Opcodes.V1_6) {
                    entry.setValue(toJava8(entry.getValue(), loader));
                    raised++;
                }
            }
        }
        return raised;
    }

    private static byte[] toJava8(byte[] original, ClassLoader loader) {
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override
            protected ClassLoader getClassLoader() {
                return loader;
            }
        };
        new ClassReader(original).accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                super.visit(Opcodes.V1_8, access, name, signature, superName, interfaces);
            }

            // Java 6 dropped the subroutines that finally blocks used to compile to
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new JSRInlinerAdapter(super.visitMethod(access, name, descriptor, signature, exceptions),
                        access, name, descriptor, signature, exceptions);
            }
        }, ClassReader.SKIP_FRAMES);
        return writer.toByteArray();
    }

    private static void preparePlugin(Path jar) throws IOException {
        final Map<String, byte[]> entries = read(jar);
        int converted = 0;
        // Paper leaves the classes of its own kind of plugin alone
        if (!entries.containsKey("paper-plugin.yml") && entries.containsKey("plugin.yml")) {
            final UnaryOperator<byte[]> rewriter = oldApiRewriter(new String(entries.get("plugin.yml"), StandardCharsets.UTF_8));
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                // Commodore can't read a module's description, which no plugin loader looks at
                if (entry.getKey().endsWith(".class") && !entry.getKey().endsWith("module-info.class")) {
                    final byte[] rewritten = rewriter.apply(entry.getValue());
                    // It writes every class anew, also the ones it has nothing to change in
                    if (!Arrays.equals(written(entry.getValue()), written(rewritten))) {
                        entry.setValue(rewritten);
                        converted++;
                    }
                }
            }
        }
        if (converted > 0) {
            write(jar, entries);
            System.out.println(jar.getFileName() + ": " + converted + " classes moved to the current API");
        }
    }

    private static UnaryOperator<byte[]> oldApiRewriter(String pluginYml) {
        final String name = find(NAME, pluginYml);
        final ApiVersion version = ApiVersion.getOrCreateVersion(find(API_VERSION, pluginYml));
        final Commodore commodore = new Commodore(compatibility -> false);
        return original -> commodore.convert(original, name, version, Set.of());
    }

    private static String find(Pattern pattern, String text) {
        final Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static byte[] written(byte[] original) {
        final ClassWriter writer = new ClassWriter(0);
        new ClassReader(original).accept(new ClassVisitor(Opcodes.ASM9, writer) { }, 0);
        return writer.toByteArray();
    }

    private static Map<String, byte[]> read(Path jar) throws IOException {
        final Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                entries.putIfAbsent(entry.getName(), zip.getInputStream(entry).readAllBytes());
            }
        }
        return entries;
    }

    private static void write(Path jar, Map<String, byte[]> entries) throws IOException {
        final Path rewritten = Path.of(jar + ".new");
        try (OutputStream file = Files.newOutputStream(rewritten); ZipOutputStream zip = new ZipOutputStream(file)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                final ZipEntry target = new ZipEntry(entry.getKey());
                target.setTimeLocal(LocalDateTime.of(1980, 1, 1, 0, 0));
                zip.putNextEntry(target);
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        Files.move(rewritten, jar, StandardCopyOption.REPLACE_EXISTING);
    }
}
