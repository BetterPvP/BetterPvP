package me.mykindos.betterpvp.core.scene.behavior;

import dev.brauw.golem.api.ShownModel;


/**
 * Scene behavior base class for handling script keyframes on one model.
 * Works on any scene entity (NPC or prop) that holds an {@link ShownModel}.
 */
public abstract class ModelScriptBehavior implements SceneBehavior, ModelScriptHandler {

    private final ShownModel model;
    private final ModelScriptDispatcher dispatcher;

    protected ModelScriptBehavior(ShownModel model, ModelScriptDispatcher dispatcher) {
        this.model = model;
        this.dispatcher = dispatcher;
    }

    @Override
    public ShownModel getModel() {
        return model;
    }

    @Override
    public void start() {
        dispatcher.register(this);
    }

    @Override
    public void stop() {
        dispatcher.unregister(this);
    }

    @Override
    public void tick() {
    }

}
