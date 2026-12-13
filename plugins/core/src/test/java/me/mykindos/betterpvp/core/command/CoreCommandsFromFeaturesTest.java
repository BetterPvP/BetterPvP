package me.mykindos.betterpvp.core.command;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.lang.reflect.Modifier;
import java.net.URL;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Core has no classpath scan for commands, so a command no feature takes would never be registered. Every concrete
 * command in core's main sources is a constructor parameter of a feature, or of the command it is a sub-command of,
 * apart from the few named here that their parent builds itself. Works on class names, as the listener check does.
 */
class CoreCommandsFromFeaturesTest {

    private static final String CORE = "me.mykindos.betterpvp.core";

    /** Built by their parent command's constructor rather than injected. */
    private static final Map<String, String> BUILT_BY_PARENT = Map.of(
            CORE + ".command.commands.qol.GamemodeCommand$SurvivalSubCommand", "GamemodeCommand",
            CORE + ".command.commands.qol.GamemodeCommand$CreativeSubCommand", "GamemodeCommand",
            CORE + ".command.commands.qol.GamemodeCommand$AdventureSubCommand", "GamemodeCommand",
            CORE + ".command.commands.qol.GamemodeCommand$SpectatorSubCommand", "GamemodeCommand");

    @Test
    void everyCoreCommandComesFromAFeatureOrItsParent() {
        final Reflections reflections = new Reflections(CORE, Scanners.SubTypes, Scanners.ConstructorsAnnotated);

        final Set<String> commands = reflections.get(Scanners.SubTypes.of(Command.class));
        final Set<String> takers = new HashSet<>(reflections.get(Scanners.SubTypes.of(Feature.class)));
        takers.addAll(commands);

        final Set<String> taken = new HashSet<>();
        for (String constructor : reflections.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
            if (takers.contains(constructor.substring(0, constructor.indexOf(".<init>(")))) {
                taken.addAll(parameters(constructor));
            }
        }

        final Set<String> missing = new TreeSet<>();
        for (String name : commands) {
            if (name.startsWith(CORE) && mainSource(name) && concrete(name) && !taken.contains(name)
                    && !BUILT_BY_PARENT.containsKey(name)) {
                missing.add(name);
            }
        }
        assertEquals(Set.of(), missing, "Commands no feature or parent command takes");
    }

    private static List<String> parameters(String constructor) {
        final String list = constructor.substring(constructor.indexOf('(') + 1, constructor.lastIndexOf(')'));
        return list.isEmpty() ? List.of() : List.of(list.split(",\\s*"));
    }

    private static boolean mainSource(String name) {
        final URL url = CoreCommandsFromFeaturesTest.class.getClassLoader()
                .getResource(name.replace('.', '/') + ".class");
        return url != null && !url.getPath().contains("/test/");
    }

    private static boolean concrete(String name) {
        if (name.matches(".*\\$\\d.*")) {
            return false;
        }
        try {
            final Class<?> type = Class.forName(name, false, CoreCommandsFromFeaturesTest.class.getClassLoader());
            return !type.isInterface() && !Modifier.isAbstract(type.getModifiers());
        } catch (ClassNotFoundException | LinkageError e) {
            return true;
        }
    }
}
