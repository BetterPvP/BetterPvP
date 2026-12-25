package me.mykindos.betterpvp.core.scene.npc;

import me.mykindos.betterpvp.core.scene.HasModels;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;

/**
 * An NPC that looks like a model. Dress it with {@link #wear} from {@link #onInit()} or a decorator, since both run
 * again each time its body spawns.
 */
public class ModeledNPC extends NPC implements HasModels {

    public ModeledNPC(SceneObjectFactory factory) {
        super(factory);
    }
}
