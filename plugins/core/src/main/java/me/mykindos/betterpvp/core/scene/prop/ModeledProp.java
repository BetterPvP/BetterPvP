package me.mykindos.betterpvp.core.scene.prop;

import me.mykindos.betterpvp.core.scene.HasModels;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;

/**
 * A {@link Prop} that looks like a model. Dress it with {@link #wear} from {@link #onInit()} or a decorator, since both
 * run again each time its body spawns.
 */
public abstract class ModeledProp extends Prop implements HasModels {

    protected ModeledProp(SceneObjectFactory factory) {
        super(factory);
    }
}
