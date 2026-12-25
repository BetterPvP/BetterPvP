package me.mykindos.betterpvp.core.scene.behavior;

import dev.brauw.golem.api.AnimationScriptEvent;
import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Hands the script keyframes that start with {@value #PREFIX} to the handlers of the model that reached them. Models
 * also carry scripts for other plugins, which it leaves alone.
 */
@Singleton
public class ModelScriptDispatcher implements Listener {

    private static final String PREFIX = "betterpvp:";

    private final Map<ShownModel, Set<ModelScriptHandler>> handlers = new IdentityHashMap<>();

    @Inject
    ModelScriptDispatcher() {
    }

    public void register(ModelScriptHandler handler) {
        handlers.computeIfAbsent(handler.getModel(), ignored -> new HashSet<>()).add(handler);
    }

    public void unregister(ModelScriptHandler handler) {
        handlers.computeIfPresent(handler.getModel(), (model, registered) -> {
            registered.remove(handler);
            return registered.isEmpty() ? null : registered;
        });
    }

    @EventHandler
    public void onScript(AnimationScriptEvent event) {
        if (!event.getScript().startsWith(PREFIX)) {
            return;
        }
        final String script = event.getScript().substring(PREFIX.length());
        // A copy, since a script can end with a handler going away.
        for (ModelScriptHandler handler : Set.copyOf(handlers.getOrDefault(event.getModel(), Set.of()))) {
            if (handler.acceptsScript(event.getPlaying(), script)) {
                handler.onScript(event.getPlaying(), script);
            }
        }
    }
}
