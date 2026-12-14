package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.BindsInstance;
import dagger.Component;
import dagger.Lazy;
import dagger.Module;
import dagger.Provides;
import dagger.multibindings.ClassKey;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapters;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The checks every plugin on Dagger runs against its features: nothing that handles events, ticks or runs as a
 * command is left out of a feature, and each feature runs on the servers its table says.
 */
public final class FeatureChecks {

    private FeatureChecks() {
    }

    /**
     * The classes under {@code packageName} that handle events, tick or are commands, or are one of
     * {@code alsoRequired}, but that no feature's injected constructor reaches. A plugin whose features are all
     * wired gets an empty set.
     */
    public static Set<String> unboundHandlers(String packageName, Class<?>... alsoRequired) {
        final Reflections reflections = new Reflections(packageName,
                Scanners.MethodsAnnotated, Scanners.ConstructorsAnnotated, Scanners.SubTypes);

        final Set<String> needed = new TreeSet<>();
        reflections.get(Scanners.MethodsAnnotated.with(EventHandler.class)).forEach(m -> needed.add(declaringClass(m)));
        reflections.get(Scanners.MethodsAnnotated.with(UpdateEvent.class)).forEach(m -> needed.add(declaringClass(m)));
        needed.addAll(reflections.get(Scanners.SubTypes.of(Command.class)));
        for (Class<?> type : alsoRequired) {
            needed.addAll(reflections.get(Scanners.SubTypes.of(type)));
        }
        needed.removeIf(name -> !name.startsWith(packageName) || !concrete(name));

        final Set<String> features = reflections.get(Scanners.SubTypes.of(Feature.class));
        if (features.isEmpty()) {
            throw new AssertionError("No features found under " + packageName);
        }
        needed.removeAll(reachableFrom(reflections, packageName, features));
        return needed;
    }

    /**
     * The feature classes a Dagger module puts into the feature map.
     */
    public static Set<Class<?>> featuresIn(Class<?> module) {
        final Set<Class<?>> features = new HashSet<>();
        for (Method method : module.getDeclaredMethods()) {
            final ClassKey key = method.getAnnotation(ClassKey.class);
            if (key != null) {
                features.add(key.value());
            }
        }
        return features;
    }

    /**
     * The listeners, commands and reload hooks the given features take whose classes Dagger builds without
     * {@code @Singleton}. A feature is built once, but an unscoped class gives each other class that asks for it an
     * instance of its own, with its own state.
     * <p>
     * The constructors are read from the class files, so a feature that also takes an optional plugin's type can be
     * checked without that plugin. A type that only loads with its plugin is skipped. A class taken through a
     * {@code Provider} is not looked at.
     */
    public static Set<String> unscopedRegistrations(Collection<Class<?>> features) {
        final Set<String> unscoped = new TreeSet<>();
        for (Class<?> type : injectedParameterTypes(features)) {
            if (unscopedRegistration(type)) {
                unscoped.add(type.getName());
            }
        }
        return unscoped;
    }

    /**
     * The listeners a feature takes that handle no Bukkit event. A class that only ticks belongs in
     * {@link Feature#tickers()}, and one that does its work when built needs no {@code Listener} at all. Registering
     * either with Bukkit adds an empty listener to every server's count.
     */
    public static Set<String> listenersWithoutHandlers(Collection<Class<?>> features) {
        final Set<String> empty = new TreeSet<>();
        for (Class<?> type : injectedParameterTypes(features)) {
            if (Listener.class.isAssignableFrom(type) && !handlesEvents(type)) {
                empty.add(type.getName());
            }
        }
        return empty;
    }

    /**
     * For each server role, the simple names of the features that run there.
     */
    public static Map<ServerRole, Set<String>> featuresPerRole(Collection<Class<?>> features) {
        final Map<ServerRole, Set<String>> table = new EnumMap<>(ServerRole.class);
        for (ServerRole role : ServerRole.values()) {
            final RoleGate gate = new RoleGate(role);
            final Set<String> running = new TreeSet<>();
            for (Class<?> feature : features) {
                if (gate.allows(feature)) {
                    running.add(feature.getSimpleName());
                }
            }
            table.put(role, running);
        }
        return table;
    }

    /**
     * The features that register items but don't run on every server role.
     * <p>
     * Players carry items from one server to the next, and a server only knows the items registered on it. An item
     * whose feature runs only on, say, event servers is an unknown item everywhere else. A feature registers an item
     * by taking it in its injected constructor and returning it from {@link Feature#content()}, so each such feature
     * must run everywhere: {@code @RunsOn(ServerRole.ALL)}, or no {@code @RunsOn} on it or its packages.
     */
    public static Set<String> itemFeaturesNotOnEveryRole(Collection<Class<?>> features) {
        final Set<String> gated = new TreeSet<>();
        for (Class<?> feature : features) {
            final boolean registersItems = Arrays.stream(feature.getDeclaredConstructors())
                    .filter(constructor -> constructor.isAnnotationPresent(Inject.class))
                    .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                    .anyMatch(BaseItem.class::isAssignableFrom);
            if (!registersItems) {
                continue;
            }
            for (ServerRole role : ServerRole.values()) {
                if (!new RoleGate(role).allows(feature)) {
                    gated.add(feature.getSimpleName() + " (not on " + role + ")");
                    break;
                }
            }
        }
        return gated;
    }

    /**
     * The classes and packages under {@code packagePrefix} whose {@link RunsOn} lets in every role without a reason to.
     * <p>
     * A class with no {@code @RunsOn} on it or its packages already runs everywhere, so that is how "every role" is
     * said. {@code @RunsOn(ServerRole.ALL)} is only for widening a class inside a package that is narrower. Listing
     * all five roles by hand reads as a choice and stops matching as soon as a role is added. Each entry is a class
     * name, or a package name for a {@code package-info}.
     */
    public static Set<String> everyRoleSpelledOut(String packagePrefix) {
        final Set<String> spelledOut = new TreeSet<>();
        final Reflections reflections = new Reflections(packagePrefix, Scanners.TypesAnnotated);
        for (String name : reflections.get(Scanners.TypesAnnotated.with(RunsOn.class))) {
            final Class<?> type = loadable(name, FeatureChecks.class.getClassLoader());
            if (type == null || !type.getName().startsWith(packagePrefix)) {
                continue;
            }
            final RunsOn runsOn = type.getAnnotation(RunsOn.class);
            if (runsOn == null) {
                continue;
            }
            final boolean listsEveryRole = !Arrays.asList(runsOn.value()).contains(ServerRole.ALL)
                    && letsInEveryRole(runsOn);
            final RunsOn enclosing = enclosingRunsOn(type);
            final boolean widensNothing = Arrays.asList(runsOn.value()).contains(ServerRole.ALL)
                    && (enclosing == null || letsInEveryRole(enclosing));
            if (listsEveryRole || widensNothing) {
                spelledOut.add(type.getSimpleName().equals("package-info") ? type.getPackageName() : type.getName());
            }
        }
        return spelledOut;
    }

    /**
     * The classes under {@code packagePrefix} that carry {@link PluginAdapter} but are not features. Only features are
     * gated by it, so on anything else it gates nothing and only suggests that it does.
     */
    public static Set<String> adaptersOffFeatures(String packagePrefix) {
        final Reflections reflections = new Reflections(packagePrefix, Scanners.TypesAnnotated);
        final Set<String> annotated = new HashSet<>(reflections.get(Scanners.TypesAnnotated.with(PluginAdapter.class)));
        annotated.addAll(reflections.get(Scanners.TypesAnnotated.with(PluginAdapters.class)));
        final Set<String> offFeatures = new TreeSet<>();
        for (String name : annotated) {
            final Class<?> type = loadable(name, FeatureChecks.class.getClassLoader());
            if (type != null && type.getName().startsWith(packagePrefix)
                    && type.getDeclaredAnnotationsByType(PluginAdapter.class).length > 0
                    && !Feature.class.isAssignableFrom(type)) {
                offFeatures.add(type.getName());
            }
        }
        return offFeatures;
    }

    /**
     * The typed configs under {@code packagePrefix} with the same simple name as one of core's. A plugin class that
     * reads both would have to import one by its full name, and logs and stack traces can't tell them apart, so a
     * plugin's config takes the plugin's name as a prefix instead.
     */
    public static Set<String> configsNamedLikeCores(String packagePrefix) {
        final Set<String> cores = new HashSet<>();
        typedConfigs("me.mykindos.betterpvp.core").forEach(type -> cores.add(type.getSimpleName()));
        final Set<String> clashing = new TreeSet<>();
        for (Class<?> type : typedConfigs(packagePrefix)) {
            if (cores.contains(type.getSimpleName())) {
                clashing.add(type.getName());
            }
        }
        return clashing;
    }

    /**
     * The singletons of another plugin that this component would build a second copy of.
     * <p>
     * A component reaches another plugin's services through the interfaces in its {@code @Component(dependencies)},
     * such as {@link CoreServices}. If one of its classes injects a type from that plugin that the interface doesn't
     * offer, Dagger doesn't fail: it builds the type itself from its {@code @Inject} constructor, and the plugin ends
     * up with its own copy of, say, core's light manager, with its own state. Each entry names the injecting class
     * and the type it would copy. A type the component's modules provide or bind themselves is not a copy.
     */
    public static Set<String> foreignSingletonCopies(Class<?> component) {
        final Component annotation = component.getAnnotation(Component.class);
        if (annotation == null) {
            throw new AssertionError(component.getName() + " is not a Dagger component");
        }

        final Map<String, Set<String>> offered = new HashMap<>();
        for (Class<?> dependency : annotation.dependencies()) {
            final String root = pluginRoot(dependency.getPackageName());
            for (Method method : dependency.getMethods()) {
                if (method.getParameterCount() == 0 && method.getReturnType() != void.class) {
                    offered.computeIfAbsent(root, key -> new HashSet<>()).add(method.getGenericReturnType().getTypeName());
                }
            }
        }

        final Set<String> provided = new HashSet<>();
        final Deque<Class<?>> modules = new ArrayDeque<>(List.of(annotation.modules()));
        final Set<Class<?>> seenModules = new HashSet<>();
        while (!modules.isEmpty()) {
            final Class<?> module = modules.pop();
            if (!seenModules.add(module)) {
                continue;
            }
            modules.addAll(List.of(module.getAnnotation(Module.class).includes()));
            for (Method method : module.getDeclaredMethods()) {
                if (method.isAnnotationPresent(Provides.class) || method.isAnnotationPresent(Binds.class)) {
                    provided.add(method.getGenericReturnType().getTypeName());
                }
            }
        }
        for (Class<?> nested : component.getDeclaredClasses()) {
            for (Method method : nested.getDeclaredMethods()) {
                for (int i = 0; i < method.getParameterCount(); i++) {
                    if (method.getParameters()[i].isAnnotationPresent(BindsInstance.class)) {
                        provided.add(method.getGenericParameterTypes()[i].getTypeName());
                    }
                }
            }
        }

        final Reflections reflections = new Reflections(component.getPackageName(),
                Scanners.ConstructorsAnnotated, Scanners.FieldsAnnotated, Scanners.MethodsAnnotated);
        final Set<String> owners = new TreeSet<>();
        reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))
                .forEach(member -> owners.add(member.substring(0, member.indexOf(".<init>("))));
        reflections.get(Scanners.FieldsAnnotated.with(Inject.class))
                .forEach(member -> owners.add(member.substring(0, member.lastIndexOf('.'))));
        reflections.get(Scanners.MethodsAnnotated.with(Provides.class))
                .forEach(member -> owners.add(declaringClass(member)));

        final Map<String, List<Type>> injected = new HashMap<>();
        for (String owner : owners) {
            final List<Type> types = new ArrayList<>();
            try {
                final Class<?> type = Class.forName(owner, false, component.getClassLoader());
                for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                    if (constructor.isAnnotationPresent(Inject.class)) {
                        types.addAll(List.of(constructor.getGenericParameterTypes()));
                    }
                }
                for (Field field : type.getDeclaredFields()) {
                    if (field.isAnnotationPresent(Inject.class)) {
                        types.add(field.getGenericType());
                    }
                }
                for (Method method : type.getDeclaredMethods()) {
                    if (method.isAnnotationPresent(Provides.class)) {
                        types.addAll(List.of(method.getGenericParameterTypes()));
                    }
                }
            } catch (ClassNotFoundException | LinkageError optionalPluginMissing) {
                // An adapter for a plugin that isn't on the test classpath. It only ever injects that plugin's types
                continue;
            }
            injected.put(owner, types);
        }

        final Set<String> copies = new TreeSet<>();
        injected.forEach((owner, types) -> {
            for (Type type : types) {
                findCopies(owner, type, offered, provided, new HashSet<>(), copies);
            }
        });
        return copies;
    }

    /**
     * Reports {@code type} when the component would build its own copy of another plugin's singleton. An unscoped
     * class of another plugin is built in this component too, so its own dependencies are followed: a singleton it
     * takes is copied just the same, though the plugin never names it.
     */
    private static void findCopies(String path, Type type, Map<String, Set<String>> offered, Set<String> provided,
                                   Set<Class<?>> seen, Set<String> copies) {
        final Type key = unwrapProvider(type);
        if (!(rawClass(key) instanceof Class<?> raw)) {
            return;
        }
        final Set<String> fromThatPlugin = offered.get(pluginRoot(raw.getPackageName()));
        if (fromThatPlugin == null || fromThatPlugin.contains(key.getTypeName())
                || provided.contains(key.getTypeName())) {
            return;
        }
        final String here = path + " -> " + key.getTypeName();
        if (daggerBuildsItself(raw)) {
            copies.add(here);
            return;
        }
        if (!seen.add(raw)) {
            return;
        }
        try {
            for (Constructor<?> constructor : raw.getDeclaredConstructors()) {
                if (constructor.isAnnotationPresent(Inject.class)) {
                    for (Type parameter : constructor.getGenericParameterTypes()) {
                        findCopies(here, parameter, offered, provided, seen, copies);
                    }
                }
            }
            for (Field field : raw.getDeclaredFields()) {
                if (field.isAnnotationPresent(Inject.class)) {
                    findCopies(here, field.getGenericType(), offered, provided, seen, copies);
                }
            }
        } catch (TypeNotPresentException | LinkageError optionalPluginMissing) {
            // Takes a type of a plugin that isn't on the test classpath, as the owners above may
        }
    }

    /** {@code me.mykindos.betterpvp.core} for anything in core, and the same depth for each plugin. */
    /**
     * The Dagger modules under the component's package that neither the component nor any module it includes
     * names. Their bindings compile, but nothing installs them, so the skills or items they bind are never built.
     * Pass the names of modules that only tests install.
     */
    public static Set<String> modulesNotInstalled(Class<?> component, Set<String> testOnly) {
        final Component annotation = component.getAnnotation(Component.class);
        if (annotation == null) {
            throw new AssertionError(component.getName() + " is not a Dagger component");
        }
        final Set<String> installed = new HashSet<>();
        final Deque<Class<?>> modules = new ArrayDeque<>(List.of(annotation.modules()));
        while (!modules.isEmpty()) {
            final Class<?> module = modules.pop();
            if (installed.add(module.getName())) {
                modules.addAll(List.of(module.getAnnotation(Module.class).includes()));
            }
        }

        final Reflections reflections = new Reflections(component.getPackageName(), Scanners.TypesAnnotated);
        final Set<String> missing = new TreeSet<>(reflections.get(Scanners.TypesAnnotated.with(Module.class)));
        missing.removeIf(name -> !name.startsWith(component.getPackageName() + "."));
        missing.removeAll(installed);
        missing.removeAll(testOnly);
        return missing;
    }

    private static String pluginRoot(String packageName) {
        final String[] parts = packageName.split("\\.");
        return String.join(".", List.of(parts).subList(0, Math.min(4, parts.length)));
    }

    private static Type unwrapProvider(Type type) {
        if (type instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> raw
                && (raw == Provider.class || raw == Lazy.class)) {
            return parameterized.getActualTypeArguments()[0];
        }
        return type;
    }

    private static Class<?> rawClass(Type type) {
        if (type instanceof Class<?> raw) {
            return raw;
        }
        if (type instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> raw) {
            return raw;
        }
        return null;
    }

    // Read from the class files, so a feature that also takes an optional plugin's type can be checked without it
    private static Set<Class<?>> injectedParameterTypes(Collection<Class<?>> features) {
        final Set<Class<?>> types = new HashSet<>();
        final Map<String, Reflections> byRoot = new HashMap<>();
        for (Class<?> feature : features) {
            final Reflections reflections = byRoot.computeIfAbsent(pluginRoot(feature.getPackageName()),
                    root -> new Reflections(root, Scanners.ConstructorsAnnotated));
            for (String constructor : reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
                if (!constructor.startsWith(feature.getName() + ".<init>(")) {
                    continue;
                }
                final String parameters = constructor.substring(constructor.indexOf('(') + 1,
                        constructor.lastIndexOf(')'));
                for (String parameter : parameters.isEmpty() ? new String[0] : parameters.split(",\s*")) {
                    final Class<?> type = loadable(parameter, feature.getClassLoader());
                    if (type != null) {
                        types.add(type);
                    }
                }
            }
        }
        return types;
    }

    private static boolean handlesEvents(Class<?> type) {
        try {
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                for (Method method : current.getDeclaredMethods()) {
                    if (method.isAnnotationPresent(EventHandler.class)) {
                        return true;
                    }
                }
            }
            return false;
        } catch (LinkageError e) {
            // Built only where an optional plugin is installed
            return true;
        }
    }

    private static boolean unscopedRegistration(Class<?> type) {
        try {
            final boolean registered = Listener.class.isAssignableFrom(type) || Command.class.isAssignableFrom(type)
                    || Reloadable.class.isAssignableFrom(type);
            return registered && !type.isAnnotationPresent(Singleton.class)
                    && Arrays.stream(type.getDeclaredConstructors()).anyMatch(c -> c.isAnnotationPresent(Inject.class));
        } catch (LinkageError e) {
            // Built only where an optional plugin is installed
            return false;
        }
    }

    private static Class<?> loadable(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    // Only a singleton Dagger can build on its own is copied silently. Anything else either fails to compile or is
    // meant to be made fresh for each user.
    private static boolean daggerBuildsItself(Class<?> type) {
        return type.isAnnotationPresent(Singleton.class)
                && Arrays.stream(type.getDeclaredConstructors()).anyMatch(c -> c.isAnnotationPresent(Inject.class));
    }

    private static Set<String> reachableFrom(Reflections reflections, String packageName, Set<String> roots) {
        final Map<String, List<String>> injectedParameters = new HashMap<>();
        for (String constructor : reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
            final String owner = constructor.substring(0, constructor.indexOf(".<init>("));
            final String parameters = constructor.substring(constructor.indexOf('(') + 1, constructor.lastIndexOf(')'));
            injectedParameters.put(owner, parameters.isEmpty() ? List.of() : List.of(parameters.split(",\s*")));
        }

        // A type a module binds, into a set or map or onto an interface, is built for whoever asks for that binding
        final Set<String> start = new HashSet<>(roots);
        for (String method : reflections.get(Scanners.MethodsAnnotated.with(Binds.class))) {
            final String parameters = method.substring(method.indexOf('(') + 1, method.lastIndexOf(')'));
            if (!parameters.isEmpty()) {
                start.addAll(List.of(parameters.split(",\s*")));
            }
        }

        final Set<String> seen = new HashSet<>();
        final Deque<String> queue = new ArrayDeque<>(start);
        while (!queue.isEmpty()) {
            final String name = queue.pop();
            if (seen.add(name)) {
                injectedParameters.getOrDefault(name, List.of()).stream()
                        .filter(parameter -> parameter.startsWith(packageName))
                        .forEach(queue::add);
            }
        }
        return seen;
    }

    // Abstract bases and interfaces are never registered themselves, only their subclasses are. Inner classes
    // can't be injected, so the object that holds one registers it.
    private static boolean concrete(String name) {
        try {
            final Class<?> type = Class.forName(name, false, FeatureChecks.class.getClassLoader());
            final boolean inner = type.isMemberClass() && !Modifier.isStatic(type.getModifiers());
            return !type.isInterface() && !Modifier.isAbstract(type.getModifiers()) && !inner;
        } catch (ClassNotFoundException e) {
            return true;
        }
    }

    private static boolean letsInEveryRole(RunsOn runsOn) {
        final Set<ServerRole> declared = EnumSet.noneOf(ServerRole.class);
        declared.addAll(Arrays.asList(runsOn.value()));
        return declared.contains(ServerRole.ALL)
                || declared.containsAll(EnumSet.complementOf(EnumSet.of(ServerRole.ALL)));
    }

    // The declaration a class or package-info would fall back to without its own, as RoleGate looks it up
    private static RunsOn enclosingRunsOn(Class<?> type) {
        for (Class<?> outer = type.getEnclosingClass(); outer != null; outer = outer.getEnclosingClass()) {
            if (outer.isAnnotationPresent(RunsOn.class)) {
                return outer.getAnnotation(RunsOn.class);
            }
        }
        String packageName = type.getPackageName();
        if (type.getSimpleName().equals("package-info")) {
            packageName = packageName.contains(".") ? packageName.substring(0, packageName.lastIndexOf('.')) : "";
        }
        while (!packageName.isEmpty()) {
            final Class<?> packageInfo = loadable(packageName + ".package-info", type.getClassLoader());
            if (packageInfo != null && packageInfo.isAnnotationPresent(RunsOn.class)) {
                return packageInfo.getAnnotation(RunsOn.class);
            }
            packageName = packageName.contains(".") ? packageName.substring(0, packageName.lastIndexOf('.')) : "";
        }
        return null;
    }

    // A typed config is a class with a static read(ExtendedYamlConfiguration) that returns itself. Read from the class
    // files first, so classes for optional plugins in the same package don't have to load.
    private static Set<Class<?>> typedConfigs(String packagePrefix) {
        final Reflections reflections = new Reflections(packagePrefix, Scanners.MethodsParameter);
        final Set<Class<?>> configs = new HashSet<>();
        for (String method : reflections.get(Scanners.MethodsParameter.with(ExtendedYamlConfiguration.class))) {
            final String owner = declaringClass(method);
            if (!method.startsWith(owner + ".read(") || !owner.startsWith(packagePrefix)) {
                continue;
            }
            final Class<?> type = loadable(owner, FeatureChecks.class.getClassLoader());
            try {
                if (type == null) {
                    continue;
                }
                final Method read = type.getDeclaredMethod("read", ExtendedYamlConfiguration.class);
                if (Modifier.isStatic(read.getModifiers()) && read.getReturnType() == type) {
                    configs.add(type);
                }
            } catch (NoSuchMethodException | LinkageError e) {
                // Not a typed config, or one built only where an optional plugin is installed
            }
        }
        return configs;
    }

    private static String declaringClass(String method) {
        final String owner = method.substring(0, method.indexOf('('));
        return owner.substring(0, owner.lastIndexOf('.'));
    }

}
