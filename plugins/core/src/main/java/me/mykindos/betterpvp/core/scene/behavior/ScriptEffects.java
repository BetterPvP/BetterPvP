package me.mykindos.betterpvp.core.scene.behavior;

import com.ticxo.modelengine.api.model.ActiveModel;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.scene.SceneEntity;
import me.mykindos.betterpvp.core.scene.effect.SceneEffectRegistry;
import org.jetbrains.annotations.NotNull;

/**
 * Makes {@link ScriptEffectBehavior}s, which play a model's script keyframes as scene effects. The dispatcher is a
 * provider so a server without ModelEngine never builds it unless a model asks.
 */
@Singleton
public class ScriptEffects {

    private final Core plugin;
    private final Provider<ModelEngineScriptDispatcher> dispatcher;
    private final SceneEffectRegistry registry;

    @Inject
    ScriptEffects(Core plugin, Provider<ModelEngineScriptDispatcher> dispatcher, SceneEffectRegistry registry) {
        this.plugin = plugin;
        this.dispatcher = dispatcher;
        this.registry = registry;
    }

    /** A behavior that plays {@code model}'s script keyframes as scene effects around {@code owner}. */
    public @NotNull ScriptEffectBehavior on(@NotNull SceneEntity owner, @NotNull ActiveModel model) {
        return new ScriptEffectBehavior(plugin, owner, model, dispatcher.get(), registry);
    }
}
