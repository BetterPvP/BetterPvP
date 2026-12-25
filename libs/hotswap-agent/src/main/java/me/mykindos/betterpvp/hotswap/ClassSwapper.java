package me.mykindos.betterpvp.hotswap;

import java.io.IOException;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.constantpool.ClassEntry;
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
        final Set<String> stale = new TreeSet<>();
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
                if (old != null && loaded.containsKey(entry.getKey())) {
                    current.initialized.putIfAbsent(entry.getKey(), old);
                }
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
            // A class this build leaves out is still there, for a later build that has it again
            current.classes.forEach(built.classes::putIfAbsent);
            built.initialized.putAll(current.initialized);
            for (Map.Entry<String, byte[]> entry : built.initialized.entrySet()) {
                if (!Arrays.equals(initializer(entry.getValue()), initializer(built.classes.get(entry.getKey())))) {
                    stale.add(entry.getKey());
                }
            }
            brandNew.put(name, added);
            next.put(name, built);
        }
        if (!reshaped.isEmpty()) {
            throw new SwapException("only method bodies can change in place, and these classes changed more: "
                    + String.join(", ", reshaped));
        }
        final int added = brandNew.values().stream().mapToInt(Map::size).sum();
        define(brandNew, loadedByJar);
        try {
            instrumentation.redefineClasses(changed.toArray(ClassDefinition[]::new));
        } catch (Exception | LinkageError e) {
            throw new SwapException("the JVM refused the new classes: " + e);
        }
        running.putAll(next);
        return changed.size() + " classes changed, " + added + " added"
                + (files.isEmpty() ? "" : ". These files need a push: " + String.join(", ", files))
                + (stale.isEmpty() ? "" : ". Static values these classes already set stay until a push: "
                + String.join(", ", stale));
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
    // extends another new class, of its own plugin or of another, has to wait for it.
    private void define(Map<String, Map<String, byte[]>> classesByJar, Map<String, Map<String, Class<?>>> loadedByJar)
            throws SwapException {
        final Map<String, Map<String, Class<?>>> hostsByJar = new HashMap<>();
        final Map<String, Set<String>> leftByJar = new HashMap<>();
        for (Map.Entry<String, Map<String, byte[]>> entry : classesByJar.entrySet()) {
            final Map<String, Class<?>> hosts = new HashMap<>();
            loadedByJar.get(entry.getKey()).values().forEach(type -> hosts.putIfAbsent(type.getPackageName(), type));
            for (String name : entry.getValue().keySet()) {
                if (!hosts.containsKey(packageOf(name))) {
                    throw new SwapException(name + " is in a package nothing was loaded from yet");
                }
            }
            hostsByJar.put(entry.getKey(), hosts);
            leftByJar.put(entry.getKey(), new HashSet<>(entry.getValue().keySet()));
        }
        LinkageError refused = null;
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Map.Entry<String, Set<String>> entry : leftByJar.entrySet()) {
                final Map<String, byte[]> classes = classesByJar.get(entry.getKey());
                for (String name : List.copyOf(entry.getValue())) {
                    try {
                        MethodHandles.privateLookupIn(hostsByJar.get(entry.getKey()).get(packageOf(name)),
                                MethodHandles.lookup()).defineClass(classes.get(name));
                        // Defined for good, also when the rest of the swap fails
                        running.get(entry.getKey()).classes.put(name, classes.get(name));
                        entry.getValue().remove(name);
                        progress = true;
                    } catch (NoClassDefFoundError e) {
                        refused = e;
                    } catch (IllegalAccessException | LinkageError e) {
                        throw new SwapException(name + " can't be added: " + e);
                    }
                }
            }
        }
        final Set<String> left = new TreeSet<>();
        leftByJar.values().forEach(left::addAll);
        if (!left.isEmpty()) {
            throw new SwapException("can't add " + left + ": " + refused);
        }
    }

    private static String packageOf(String name) {
        return name.substring(0, Math.max(0, name.lastIndexOf('.')));
    }

    // The static initializer alone, written afresh so that line numbers and the rest of the class make no difference
    private static byte[] initializer(byte[] bytes) {
        final ClassFile format = ClassFile.of(ClassFile.LineNumbersOption.DROP_LINE_NUMBERS,
                ClassFile.DebugElementsOption.DROP_DEBUG, ClassFile.StackMapsOption.DROP_STACK_MAPS);
        final ClassModel model = format.parse(bytes);
        return format.build(model.thisClass().asSymbol(), type -> model.methods().stream()
                .filter(method -> method.methodName().equalsString("<clinit>"))
                .forEach(type::with));
    }

    // What the JVM keeps fixed: the supertypes, the nest a nested or anonymous class belongs to, record components and
    // permitted subclasses, and the name, type and flags of every field and method. Fields and interfaces also keep
    // their order.
    private static Set<String> shape(byte[] bytes) {
        final ClassModel model = ClassFile.of().parse(bytes);
        final Set<String> shape = new HashSet<>();
        shape.add("flags " + model.flags().flagsMask());
        model.superclass().ifPresent(type -> shape.add("extends " + type.asInternalName()));
        shape.add("implements " + model.interfaces().stream().map(ClassEntry::asInternalName).toList());
        model.findAttribute(Attributes.nestHost()).ifPresent(nest -> shape.add("in " + nest.nestHost().asInternalName()));
        model.findAttribute(Attributes.nestMembers()).ifPresent(nest -> nest.nestMembers()
                .forEach(type -> shape.add("nests " + type.asInternalName())));
        model.findAttribute(Attributes.permittedSubclasses()).ifPresent(sealed -> sealed.permittedSubclasses()
                .forEach(type -> shape.add("permits " + type.asInternalName())));
        model.findAttribute(Attributes.record()).ifPresent(type -> type.components()
                .forEach(component -> shape.add("component " + component.name() + component.descriptor())));
        shape.add("fields " + model.fields().stream()
                .map(field -> field.flags().flagsMask() + " " + field.fieldName() + field.fieldType()).toList());
        model.methods().forEach(method -> shape.add("method " + method.flags().flagsMask() + method.methodName()
                + method.methodType()));
        return shape;
    }
}
