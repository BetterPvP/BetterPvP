package me.mykindos.betterpvp.core.models;

import dev.brauw.golem.api.Forma;
import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

/**
 * Shows Golem's models. A model that isn't loaded is an error that names it, since what asked for it can't work without.
 * <p>
 * Golem starts after Core, so it is looked up for each call. Only what runs while the server is up can use this.
 */
@Singleton
public class Models {

    private final Provider<Forma> forma;

    @Inject
    Models(Provider<Forma> forma) {
        this.forma = forma;
    }

    /** Stands a model at a place, facing the location's yaw, until it's removed. It plays nothing by itself. */
    public @NotNull ShownModel place(@NotNull String model, @NotNull Location at) {
        return forma.get().spawn(model, at).orElseThrow(() -> missing(model));
    }

    /** Puts a model on an entity, which hides the entity itself. It goes when the entity does. */
    public @NotNull ShownModel wear(@NotNull Entity entity, @NotNull String model) {
        return forma.get().wearer(entity).add(model).orElseThrow(() -> missing(model));
    }

    private static IllegalStateException missing(String model) {
        return new IllegalStateException("Golem has no model named " + model);
    }
}
