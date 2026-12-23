package me.mykindos.betterpvp.hotswap;

import java.io.IOException;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.instrument.ClassDefinition;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Brings the classes of running plugins up to newer builds of their jars. Existing objects keep their fields and run
 * the new code from their next call on. All the classes of a swap change together or not at all.
 */
public final class ClassSwapper {

    private final Instrumentation instrumentation;
    // What earlier swaps made of each class, by jar, since the jar a plugin was loaded from stays as it was
    private final Map<String, PluginJar> running = new HashMap<>();

    public ClassSwapper(Instrumentation instrumentation) {
        this.instrumentation = instrumentation;
    }

    /** Swaps in the classes of {@code jars} that differ, each into the plugin loaded from a jar of the same name. */
    public String swap(List<Path> jars) throws IOException, SwapException {
        final Map<String, Map<String, Class<?>>> loadedByJar = loadedClasses();
        final List<ClassDefinition> changed = new ArrayList<>();
        final Map<String, PluginJar> next = new HashMap<>();
        final Map<String, Map<String, byte[]>> brandNew = new HashMap<>();
        final Set<String> reshaped = new TreeSet<>();
        final Set<String> files = new TreeSet<>();
        for (Path jar : jars) {
            final String name = jar.getFileName().toString();
            final Map<String, Class<?>> loaded = loadedByJar.get(name);
            if (loaded == null) {
                throw new SwapException("no plugin was loaded from " + name);
            }
            final Class<?> any = loaded.values().iterator().next();
            if (!running.containsKey(name)) {
                running.put(name, PluginJar.read(source(any)));
            }
            final PluginJar current = running.get(name);
            final PluginJar built = PluginJar.read(jar);
            final Map<String, byte[]> added = new HashMap<>();
            for (Map.Entry<String, byte[]> entry : built.classes.entrySet()) {
                final byte[] old = current.classes.get(entry.getKey());
                if (old != null && Arrays.equals(old, entry.getValue())) {
                    continue;
                }
                Class<?> type = loaded.get(entry.getKey());
                if (type == null && old != null) {
                    // Left alone, it would load later from the old jar
                    type = load(entry.getKey(), any.getClassLoader());
                }
                if (type == null) {
                    added.put(entry.getKey(), entry.getValue());
                    continue;
                }
                changed.add(new ClassDefinition(type, entry.getValue()));
                if (old != null && !shape(old).equals(shape(entry.getValue()))) {
                    reshaped.add(entry.getKey());
                }
            }
            for (Map.Entry<String, String> entry : built.files.entrySet()) {
                if (!entry.getValue().equals(current.files.get(entry.getKey()))) {
                    files.add(entry.getKey());
                }
            }
            // The plugin still reads its files from the old jar
            built.files.clear();
            built.files.putAll(current.files);
            brandNew.put(name, added);
            next.put(name, built);
        }
        if (!reshaped.isEmpty()) {
            throw new SwapException("only method bodies can change in place, and these classes changed more: "
                    + String.join(", ", reshaped));
        }
        int added = 0;
        for (Map.Entry<String, Map<String, byte[]>> entry : brandNew.entrySet()) {
            define(entry.getValue(), loadedByJar.get(entry.getKey()), running.get(entry.getKey()));
            added += entry.getValue().size();
        }
        try {
            instrumentation.redefineClasses(changed.toArray(ClassDefinition[]::new));
        } catch (Exception | LinkageError e) {
            throw new SwapException("the JVM refused the new classes: " + e);
        }
        running.putAll(next);
        return changed.size() + " classes changed, " + added + " added"
                + (files.isEmpty() ? "" : ". These files need a push: " + String.join(", ", files));
    }

    private Map<String, Map<String, Class<?>>> loadedClasses() {
        final Map<String, Map<String, Class<?>>> loaded = new HashMap<>();
        for (Class<?> type : instrumentation.getAllLoadedClasses()) {
            if (type.isArray() || type.isHidden() || type.getClassLoader() == null) {
                continue;
            }
            final CodeSource source = type.getProtectionDomain().getCodeSource();
            final URL location = source == null ? null : source.getLocation();
            if (location != null && location.getPath().endsWith(".jar")) {
                final String jar = location.getPath().substring(location.getPath().lastIndexOf('/') + 1);
                loaded.computeIfAbsent(jar, ignored -> new HashMap<>()).put(type.getName(), type);
            }
        }
        return loaded;
    }

    private static Path source(Class<?> type) throws SwapException {
        try {
            return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new SwapException("can't find the jar of " + type.getName() + ": " + e.getMessage());
        }
    }

    private static Class<?> load(String name, ClassLoader loader) throws SwapException {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            throw new SwapException(name + " changed but can't be loaded: " + e);
        }
    }

    // A new class is defined through a loaded one of its package, which gives it the plugin's class loader. One that
    // extends another new class has to wait for it.
    private static void define(Map<String, byte[]> classes, Map<String, Class<?>> loaded, PluginJar current)
            throws SwapException {
        final Map<String, Class<?>> hosts = new HashMap<>();
        loaded.values().forEach(type -> hosts.putIfAbsent(type.getPackageName(), type));
        for (String name : classes.keySet()) {
            if (!hosts.containsKey(packageOf(name))) {
                throw new SwapException(name + " is in a package nothing was loaded from yet");
            }
        }
        final Set<String> left = new HashSet<>(classes.keySet());
        LinkageError refused = null;
        boolean progress = true;
        while (!left.isEmpty() && progress) {
            progress = false;
            for (String name : List.copyOf(left)) {
                try {
                    MethodHandles.privateLookupIn(hosts.get(packageOf(name)), MethodHandles.lookup())
                            .defineClass(classes.get(name));
                    // Defined for good, also when the rest of the swap fails
                    current.classes.put(name, classes.get(name));
                    left.remove(name);
                    progress = true;
                } catch (NoClassDefFoundError e) {
                    refused = e;
                } catch (IllegalAccessException | LinkageError e) {
                    throw new SwapException(name + " can't be added: " + e);
                }
            }
        }
        if (!left.isEmpty()) {
            throw new SwapException("can't add " + new TreeSet<>(left) + ": " + refused);
        }
    }

    private static String packageOf(String name) {
        return name.substring(0, Math.max(0, name.lastIndexOf('.')));
    }

    // What the JVM keeps fixed: the supertypes, the nest a nested or anonymous class belongs to, record components and
    // permitted subclasses, and the name, type and flags of every field and method
    private static Set<String> shape(byte[] bytes) {
        final ClassModel model = ClassFile.of().parse(bytes);
        final Set<String> shape = new HashSet<>();
        shape.add("flags " + model.flags().flagsMask());
        model.superclass().ifPresent(type -> shape.add("extends " + type.asInternalName()));
        model.interfaces().forEach(type -> shape.add("implements " + type.asInternalName()));
        model.findAttribute(Attributes.nestHost()).ifPresent(nest -> shape.add("in " + nest.nestHost().asInternalName()));
        model.findAttribute(Attributes.nestMembers()).ifPresent(nest -> nest.nestMembers()
                .forEach(type -> shape.add("nests " + type.asInternalName())));
        model.findAttribute(Attributes.permittedSubclasses()).ifPresent(sealed -> sealed.permittedSubclasses()
                .forEach(type -> shape.add("permits " + type.asInternalName())));
        model.findAttribute(Attributes.record()).ifPresent(type -> type.components()
                .forEach(component -> shape.add("component " + component.name() + component.descriptor())));
        model.fields().forEach(field -> shape.add("field " + field.flags().flagsMask() + field.fieldName()
                + field.fieldType()));
        model.methods().forEach(method -> shape.add("method " + method.flags().flagsMask() + method.methodName()
                + method.methodType()));
        return shape;
    }
}
