package me.mykindos.betterpvp.core.framework.feature;

import dagger.Binds;
import dagger.multibindings.ClassKey;
import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.event.EventHandler;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumMap;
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

    private static String declaringClass(String method) {
        final String owner = method.substring(0, method.indexOf('('));
        return owner.substring(0, owner.lastIndexOf('.'));
    }

}
