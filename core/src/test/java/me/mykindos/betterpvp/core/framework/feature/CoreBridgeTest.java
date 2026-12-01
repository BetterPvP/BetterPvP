package me.mykindos.betterpvp.core.framework.feature;

import com.google.inject.Binding;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.spi.Element;
import com.google.inject.spi.Elements;
import dagger.Binds;
import dagger.Component;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ElementsIntoSet;
import dagger.multibindings.IntoSet;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.types.loaded.IConfigAchievementLoader;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.SubCommand;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.logging.formatters.ILogFormatter;
import me.mykindos.betterpvp.core.stats.Leaderboard;
import me.mykindos.betterpvp.core.tips.Tip;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;
import org.mockito.exceptions.base.MockitoException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * While core is half on Dagger, every core service must exist once. These tests fail when a service Dagger builds
 * could also be built by Guice.
 */
class CoreBridgeTest {

    private static final Pattern IMPORT = Pattern.compile("^import ([\\w.]+)\\.(\\w+);", Pattern.MULTILINE);
    private static final Pattern PACKAGE = Pattern.compile("^package ([\\w.]+);", Pattern.MULTILINE);
    /** An injected constructor or method, whose parameters Guice or Dagger fill. */
    private static final Pattern INJECTED_CONSTRUCTOR = Pattern.compile("@Inject\\s+(?:public |protected |private )?(?:void )?\\w+\\s*\\(([^)]*)\\)");
    private static final Pattern INJECTED_FIELD = Pattern.compile("@Inject\\s+(?:@[\\w.]+(?:\\([^)]*\\))?\\s+)*(?:private |protected |public )?(?:final )?([\\w.]+)(?:<[^;=]*>)?\\s+\\w+\\s*;");
    /**
     * What core's loaders scan for by supertype, each built through Guice.
     */
    private static final List<Class<?>> SCANNED_SUPERTYPES = List.of(Command.class, IAchievement.class,
            IAchievementCategory.class, IConfigAchievementLoader.class, ILogFormatter.class, Leaderboard.class,
            Reloadable.class, SmartBlock.class);
    /**
     * What a feature can register, so core's scans skip it. A class of any other kind is scanned even when a feature
     * builds it.
     */
    private static final List<Class<?>> FEATURE_REGISTERED = List.of(BaseItem.class, Command.class,
            IAchievement.class, IAchievementCategory.class, IConfigAchievementLoader.class, Leaderboard.class,
            Listener.class, Reloadable.class, SmartBlock.class, Tip.class);
    private static final Pattern SET_PARAMETER = Pattern.compile("\\bSet<\\s*(\\w+)\\s*>");
    private static final Pattern LOOKUP = Pattern.compile("getInstance\\(\\s*([\\w.]+)\\.class\\s*\\)");

    /**
     * A service Dagger takes from Guice must not also be bridged into Guice: Dagger would ask Guice for it, and Guice
     * would hand the question straight back to Dagger. Two lanes can end up there when one moves a service to Dagger
     * while the other still lists it as Guice-built.
     */
    @Test
    void noServiceIsTakenFromGuiceAndBridgedToGuice() {
        final Set<String> both = names(Arrays.stream(GuiceOwnedServices.class.getMethods())
                .filter(method -> method.getParameterCount() == 0)
                .map(Method::getReturnType)
                .collect(Collectors.toSet()));
        both.retainAll(names(bridged()));
        assertEquals(Set.of(), both, "These are listed as Guice-built and also bridged from Dagger into Guice");
    }

    @Test
    void theBridgeBindsExactlyTheServicesThatMoved() {
        final Set<Class<?>> services = bridged();
        services.remove(TypedConfig.class);
        assertEquals(names(movedServices()), names(services));
    }

    @Test
    void theBridgeBindsEveryTypedConfigTheComponentProvides() {
        final Set<Key<?>> keys = bridgedKeys();
        for (Method method : componentOnlyMethods()) {
            if (method.getReturnType() == TypedConfig.class) {
                assertTrue(keys.contains(Key.get(method.getGenericReturnType())), method.getName() + " is not bridged");
            }
        }
    }

    @Test
    void guiceGetsWhatTheComponentProvidesForEachMovedService() throws Exception {
        final CoreComponent component = mock(CoreComponent.class);
        final Map<Method, Object> provided = new HashMap<>();
        for (Method method : CoreComponent.class.getMethods()) {
            if (movedServices().contains(method.getReturnType()) || method.getReturnType() == TypedConfig.class) {
                final Object standIn;
                try {
                    standIn = mock(method.getReturnType());
                } catch (MockitoException unmockable) {
                    // Items need a running server to load, so there is no stand-in. The bridge still binds them, which
                    // theBridgeBindsExactlyTheServicesThatMoved checks
                    continue;
                }
                when(method.invoke(component)).thenReturn(standIn);
                provided.put(method, standIn);
            }
        }
        final Injector guice = Guice.createInjector(new CoreBridgeModule(component));
        provided.forEach((method, standIn) -> assertSame(standIn, guice.getInstance(Key.get(method.getGenericReturnType())),
                method.getName() + " differs in Guice"));
    }

    @Test
    void everyMovedServiceIsADaggerSingletonWithAnInjectedConstructor() {
        final Set<Class<?>> provided = providedByModules();
        for (Class<?> service : movedServices()) {
            if (service.isInterface() || provided.contains(service)) {
                continue;
            }
            assertTrue(service.isAnnotationPresent(Singleton.class),
                    service.getSimpleName() + " needs jakarta's @Singleton, or Dagger builds a new one each time it is asked");
            assertTrue(hasInjectedConstructor(service),
                    service.getSimpleName() + " needs a constructor with jakarta's @Inject for Dagger to build it");
        }
    }

    @Test
    void noGuiceConsumerCanBuildItsOwnCopyOfADaggerService() {
        final Set<Class<?>> daggerBuilt = daggerBuilt();
        final Set<String> daggerNames = names(daggerBuilt);
        final Set<String> bridged = names(bridged());

        final Set<String> unbridged = new TreeSet<>();
        for (Path source : sources()) {
            final String text = read(source);
            final String owner = owner(text, source);
            if (daggerNames.contains(owner)) {
                continue;
            }
            for (String type : injectedTypes(text)) {
                if (daggerNames.contains(type) && !bridged.contains(type)) {
                    unbridged.add(type + " in " + owner);
                }
            }
        }
        assertEquals(Set.of(), unbridged, "Dagger builds these, but Guice would build another copy for these classes");
    }

    @Test
    void noGuiceClassInjectsASetOnlyDaggerFills() {
        final Set<String> daggerNames = names(daggerBuilt());
        final Set<String> elements = multiboundElements();

        final Set<String> stranded = new TreeSet<>();
        for (Path source : sources()) {
            final String text = read(source);
            final String owner = owner(text, source);
            if (daggerNames.contains(owner)) {
                continue;
            }
            final Matcher constructors = INJECTED_CONSTRUCTOR.matcher(text);
            while (constructors.find()) {
                final Matcher sets = SET_PARAMETER.matcher(constructors.group(1));
                while (sets.find()) {
                    if (elements.contains(sets.group(1))) {
                        stranded.add("Set<" + sets.group(1) + "> in " + owner);
                    }
                }
            }
        }
        assertEquals(Set.of(), stranded, "Only Dagger fills these sets, so Guice cannot build the classes that take them");
    }

    /**
     * The element types, by simple name, of every set core's modules contribute to.
     */
    private static Set<String> multiboundElements() {
        final Set<String> elements = new HashSet<>();
        for (Class<?> module : componentModules()) {
            for (Method method : module.getDeclaredMethods()) {
                if (method.isAnnotationPresent(IntoSet.class)) {
                    elements.add(method.getReturnType().getSimpleName());
                } else if (method.isAnnotationPresent(ElementsIntoSet.class)
                        && method.getGenericReturnType() instanceof ParameterizedType set) {
                    final Type element = set.getActualTypeArguments()[0];
                    elements.add(((Class<?>) (element instanceof ParameterizedType generic ? generic.getRawType() : element))
                            .getSimpleName());
                }
            }
        }
        return elements;
    }

    @Test
    void everyScannedClassDaggerBuildsIsBridged() {
        final Set<String> bridged = names(bridged());
        final Set<Class<?>> featureOwned = featureOwned();
        final Set<String> unbridged = names(daggerBuilt().stream()
                .filter(type -> !(featureOwned.contains(type) && registrableByFeature(type)))
                .filter(CoreBridgeTest::foundByScan)
                .collect(Collectors.toSet()));
        unbridged.removeAll(bridged);
        assertEquals(Set.of(), unbridged, "Core's loaders find these by scanning and ask Guice for them, so Guice would build another copy");
    }

    /**
     * Whether core's loaders find a class by scanning and ask Guice for it.
     */
    private static boolean foundByScan(Class<?> type) {
        final boolean concrete = !type.isInterface() && !Modifier.isAbstract(type.getModifiers());
        if (Feature.class.isAssignableFrom(type)) {
            return false;
        }
        return type.isAnnotationPresent(BPvPListener.class) || type.getAnnotationsByType(PluginAdapter.class).length > 0
                || type.isAnnotationPresent(ItemKey.class) || type.isAnnotationPresent(SubCommand.class)
                || (concrete && SCANNED_SUPERTYPES.stream().anyMatch(supertype -> supertype.isAssignableFrom(type)));
    }

    private static boolean registrableByFeature(Class<?> type) {
        return FEATURE_REGISTERED.stream().anyMatch(kind -> kind.isAssignableFrom(type));
    }

    /**
     * The core services Dagger builds: those {@link CoreServices} lists, and the ones only {@link CoreComponent} hands
     * out, for Guice consumers inside core. The plugin itself is handed to both Dagger and Guice, so neither builds it.
     */
    private static Set<Class<?>> movedServices() {
        final Set<Class<?>> guiceOwned = Arrays.stream(GuiceOwnedServices.class.getMethods())
                .filter(method -> method.getParameterCount() == 0)
                .map(Method::getReturnType)
                .collect(Collectors.toSet());
        final Set<Class<?>> moved = Arrays.stream(CoreServices.class.getMethods())
                .map(Method::getReturnType)
                .filter(type -> !guiceOwned.contains(type) && type != Core.class)
                .collect(Collectors.toCollection(HashSet::new));
        componentOnlyMethods().stream()
                .filter(method -> !method.isSynthetic() && method.getReturnType() != TypedConfig.class
                        && method.getReturnType() != Map.class)
                .map(Method::getReturnType)
                .forEach(moved::add);
        return moved;
    }

    /**
     * Everything Dagger builds for those services: the services, what its modules build them from and what their
     * injected constructors need from core, stopping at what Guice still owns.
     */
    private static Set<Class<?>> daggerBuilt() {
        // A module builds its types whether or not a moved service asks for them
        final Set<Class<?>> roots = new HashSet<>(movedServices());
        roots.addAll(fromModules().keySet());
        return reachableFrom(roots);
    }

    /**
     * What core's features build and register. Core's scans skip what a feature registered, so these need no bridge
     * for the loaders, only for Guice classes that inject them.
     */
    private static Set<Class<?>> featureOwned() {
        final List<Type> features = fromModules().getOrDefault(Feature.class, List.of());
        return reachableFrom(features.stream().map(CoreBridgeTest::provided).collect(Collectors.toSet()));
    }

    private static Set<Class<?>> reachableFrom(Set<Class<?>> roots) {
        final Set<Class<?>> guiceOwned = Arrays.stream(GuiceOwnedServices.class.getMethods())
                .filter(method -> method.getParameterCount() == 0)
                .map(Method::getReturnType)
                .collect(Collectors.toSet());
        final Map<Class<?>, List<Type>> fromModules = fromModules();
        final Set<Class<?>> seen = new HashSet<>();
        final Set<Class<?>> built = new HashSet<>();
        final Deque<Class<?>> queue = new ArrayDeque<>(roots);
        while (!queue.isEmpty()) {
            final Class<?> type = queue.pop();
            if (!seen.add(type)) {
                continue;
            }
            // A module can build a JDK type, such as a set of items, out of core classes
            fromModules.getOrDefault(type, List.of()).stream().map(CoreBridgeTest::provided).forEach(queue::add);
            if (!type.getName().startsWith("me.mykindos.betterpvp.core.") || guiceOwned.contains(type) || type == Core.class) {
                continue;
            }
            built.add(type);
            injectionPoints(type).stream().map(CoreBridgeTest::provided).forEach(queue::add);
        }
        return built;
    }

    /**
     * What Dagger fills for a class: its injected constructor's parameters, and its injected methods', which Dagger
     * fills once it has built the instance. A class that refers to the server's own classes (NMS) cannot be linked in
     * a unit test, so it adds nothing here.
     */
    private static List<Type> injectionPoints(Class<?> type) {
        final List<Type> points = new ArrayList<>();
        try {
            for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                if (constructor.isAnnotationPresent(Inject.class)) {
                    points.addAll(List.of(constructor.getGenericParameterTypes()));
                }
            }
            for (Method method : type.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Inject.class)) {
                    points.addAll(List.of(method.getGenericParameterTypes()));
                }
            }
        } catch (LinkageError serverClasses) {
            return List.of();
        }
        return points;
    }

    /**
     * Whether a class has a constructor with jakarta's {@code @Inject}. One that refers to the server's own classes
     * (NMS) cannot be linked in a unit test, so its source is read instead.
     */
    private static boolean hasInjectedConstructor(Class<?> type) {
        try {
            return Arrays.stream(type.getDeclaredConstructors()).anyMatch(c -> c.isAnnotationPresent(Inject.class));
        } catch (LinkageError serverClasses) {
            final Path source = Path.of("src/main/java", type.getName().replace('.', '/') + ".java");
            return Pattern.compile("@Inject\\s+(?:public |protected )?" + type.getSimpleName() + "\\s*\\(")
                    .matcher(read(source)).find();
        }
    }

    /**
     * Each type the component's modules bind or provide, and what its module method takes to build it.
     */
    private static Map<Class<?>, List<Type>> fromModules() {
        final Map<Class<?>, List<Type>> fromModules = new HashMap<>();
        for (Class<?> module : componentModules()) {
            for (Method method : module.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Binds.class) || method.isAnnotationPresent(Provides.class)) {
                    fromModules.computeIfAbsent(method.getReturnType(), type -> new ArrayList<>())
                            .addAll(List.of(method.getGenericParameterTypes()));
                }
            }
        }
        return fromModules;
    }

    /**
     * The types the component's modules build with a {@code @Provides} method, which need no injected constructor.
     */
    private static Set<Class<?>> providedByModules() {
        final Set<Class<?>> provided = new HashSet<>();
        for (Class<?> module : componentModules()) {
            for (Method method : module.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Provides.class)) {
                    provided.add(method.getReturnType());
                }
            }
        }
        return provided;
    }

    private static Class<?> provided(Type type) {
        if (type instanceof ParameterizedType parameterized && parameterized.getRawType() == Provider.class) {
            return provided(parameterized.getActualTypeArguments()[0]);
        }
        if (type instanceof ParameterizedType parameterized) {
            return (Class<?>) parameterized.getRawType();
        }
        return (Class<?>) type;
    }

    /**
     * The modules the component lists, with each one's includes, since every lane keeps its features in a module of
     * its own that {@link CoreFeaturesModule} includes.
     */
    private static List<Class<?>> componentModules() {
        final List<Class<?>> modules = new ArrayList<>();
        final Deque<Class<?>> pending = new ArrayDeque<>(
                List.of(CoreComponent.class.getAnnotation(Component.class).modules()));
        while (!pending.isEmpty()) {
            final Class<?> module = pending.poll();
            if (!modules.contains(module)) {
                modules.add(module);
                pending.addAll(List.of(module.getAnnotation(Module.class).includes()));
            }
        }
        return modules;
    }

    /**
     * What the component hands out beyond {@link CoreServices}: its own methods and those of each lane's provisions
     * interface.
     */
    private static List<Method> componentOnlyMethods() {
        return Arrays.stream(CoreComponent.class.getMethods())
                .filter(method -> method.getDeclaringClass() != CoreServices.class)
                .toList();
    }

    private static Set<Class<?>> bridged() {
        return bridgedKeys().stream()
                .map(key -> key.getTypeLiteral().getRawType())
                .collect(Collectors.toCollection(HashSet::new));
    }

    private static Set<Key<?>> bridgedKeys() {
        final List<Element> elements = Elements.getElements(new CoreBridgeModule(mock(CoreComponent.class)));
        return elements.stream()
                .filter(Binding.class::isInstance)
                .map(element -> ((Binding<?>) element).getKey())
                .collect(Collectors.toSet());
    }

    /**
     * Every Java source of the plugins and private modules, which is where Guice consumers live.
     */
    private static List<Path> sources() {
        final Path root = Path.of("..").toAbsolutePath().normalize();
        final List<Path> sourceRoots = new ArrayList<>();
        try (Stream<Path> modules = Files.list(root)) {
            modules.map(module -> module.resolve("src/main/java")).filter(Files::isDirectory).forEach(sourceRoots::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        final Path privateModules = root.resolve("private");
        if (Files.isDirectory(privateModules)) {
            try (Stream<Path> modules = Files.list(privateModules)) {
                modules.map(module -> module.resolve("src/main/java")).filter(Files::isDirectory).forEach(sourceRoots::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        assertTrue(sourceRoots.stream().anyMatch(path -> path.toString().contains("clans")), "Clans sources not found from " + root);

        final List<Path> sources = new ArrayList<>();
        for (Path sourceRoot : sourceRoots) {
            try (Stream<Path> files = Files.walk(sourceRoot)) {
                files.filter(path -> path.toString().endsWith(".java")).forEach(sources::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return sources;
    }

    /**
     * The fully qualified types a source injects or looks up, as far as its imports and package resolve them.
     */
    private static Set<String> injectedTypes(String text) {
        final Map<String, String> imports = new HashMap<>();
        final Matcher importMatcher = IMPORT.matcher(text);
        while (importMatcher.find()) {
            imports.put(importMatcher.group(2), importMatcher.group(1) + "." + importMatcher.group(2));
        }
        final Matcher packageMatcher = PACKAGE.matcher(text);
        final String pkg = packageMatcher.find() ? packageMatcher.group(1) : "";

        final Set<String> simpleNames = new HashSet<>();
        final Matcher constructors = INJECTED_CONSTRUCTOR.matcher(text);
        while (constructors.find()) {
            for (String parameter : constructors.group(1).split(",")) {
                final String[] words = parameter.replaceAll("@[\\w.]+(\\([^)]*\\))?", "").trim().split("\\s+");
                if (words.length >= 2) {
                    simpleNames.add(unwrapProvider(words[words.length - 2]));
                }
            }
        }
        final Matcher fields = INJECTED_FIELD.matcher(text);
        while (fields.find()) {
            simpleNames.add(fields.group(1));
        }
        final Matcher lookups = LOOKUP.matcher(text);
        while (lookups.find()) {
            simpleNames.add(lookups.group(1));
        }

        final Set<String> resolved = new HashSet<>();
        for (String name : simpleNames) {
            final String raw = name.replaceAll("<.*", "");
            if (raw.contains(".")) {
                resolved.add(raw);
            } else if (imports.containsKey(raw)) {
                resolved.add(imports.get(raw));
            } else {
                resolved.add(pkg + "." + raw);
            }
        }
        return resolved;
    }

    private static String unwrapProvider(String type) {
        final Matcher provider = Pattern.compile("(?:Provider|Lazy)<([\\w.]+)>").matcher(type);
        return provider.matches() ? provider.group(1) : type;
    }

    private static String owner(String text, Path source) {
        final Matcher packageMatcher = PACKAGE.matcher(text);
        final String pkg = packageMatcher.find() ? packageMatcher.group(1) : "";
        final String file = source.getFileName().toString();
        return pkg + "." + file.substring(0, file.length() - ".java".length());
    }

    private static String read(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Set<String> names(Set<Class<?>> types) {
        return types.stream().map(Class::getName).collect(Collectors.toCollection(TreeSet::new));
    }

}
