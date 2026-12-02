package me.mykindos.betterpvp.core.command.commands.admin;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.event.EventHandler;
import org.junit.jupiter.api.Test;
import org.reflections.Reflections;
import org.reflections.scanners.Scanners;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Nothing scans core's command package for listeners or tickers, so a class there with an event handler or an
 * {@link UpdateEvent} only runs if a feature takes it. {@link NetworkCompletions} once lost its refresh this way, which
 * left admin command completions on whatever the first fetch got. Works on class names, so the commands don't have to
 * load.
 */
class AdminCommandsFeatureTest {

    private static final String COMMANDS = "me.mykindos.betterpvp.core.command";

    @Test
    void everyListenerAndTickerInTheCommandPackageComesFromAFeature() {
        final Reflections reflections = new Reflections(COMMANDS, Scanners.MethodsAnnotated, Scanners.SubTypes,
                Scanners.ConstructorsAnnotated);
        final Reflections features = new Reflections("me.mykindos.betterpvp.core", Scanners.SubTypes,
                Scanners.ConstructorsAnnotated);

        final Set<String> needed = new TreeSet<>();
        reflections.get(Scanners.MethodsAnnotated.with(EventHandler.class)).forEach(m -> needed.add(owner(m)));
        reflections.get(Scanners.MethodsAnnotated.with(UpdateEvent.class)).forEach(m -> needed.add(owner(m)));
        needed.removeIf(name -> !name.startsWith(COMMANDS) || name.contains("Test") || name.matches(".*\\$\\d.*"));

        final Set<String> featureTypes = features.get(Scanners.SubTypes.of(Feature.class));
        final Set<String> handedOver = new HashSet<>();
        for (String constructor : features.get(Scanners.ConstructorsAnnotated.with(Inject.class))) {
            if (featureTypes.contains(constructor.substring(0, constructor.indexOf(".<init>(")))) {
                handedOver.addAll(parameters(constructor));
            }
        }

        needed.removeAll(handedOver);
        assertEquals(Set.of(), needed, "Listeners and tickers no feature takes");
    }

    private static String owner(String method) {
        final String beforeParameters = method.substring(0, method.indexOf('('));
        return beforeParameters.substring(0, beforeParameters.lastIndexOf('.'));
    }

    private static List<String> parameters(String constructor) {
        final String list = constructor.substring(constructor.indexOf('(') + 1, constructor.lastIndexOf(')'));
        return list.isEmpty() ? List.of() : List.of(list.split(",\\s*"));
    }
}
