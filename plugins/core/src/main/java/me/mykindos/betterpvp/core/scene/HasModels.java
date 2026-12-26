package me.mykindos.betterpvp.core.scene;

import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.Wearer;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A {@link SceneEntity} whose body wears Golem models. The models come off by themselves when the body goes, so a body
 * that spawns again has to be dressed again.
 */
public interface HasModels {

    SceneObjectFactory getFactory();

    Entity getEntity();

    boolean isInitialized();

    /** What the body wears, or {@code null} while there is no body. */
    default @Nullable Wearer getWearer() {
        return isInitialized() ? getFactory().getModels().wearer(getEntity()) : null;
    }

    /** Puts a model on the body, which hides the body itself. */
    default @NotNull ShownModel wear(@NotNull String model) {
        return getFactory().getModels().wear(getEntity(), model);
    }

    /** Puts a model on the body that looks like {@code skin} wherever the two have the same bone. */
    default @NotNull ShownModel wear(@NotNull String model, @NotNull String skin) {
        return getFactory().getModels().wear(getEntity(), model, skin);
    }
}
