package me.mykindos.betterpvp.core.models;

import dev.brauw.golem.api.Forma;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.Wearer;
import dev.brauw.golem.format.Model;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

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

    /** Puts a model on an entity that looks like {@code skin} wherever the two have the same bone. */
    public @NotNull ShownModel wear(@NotNull Entity entity, @NotNull String model, @NotNull String skin) {
        final ShownModel worn = wear(entity, model);
        if (!worn.setSkin(skin)) {
            throw missing(skin);
        }
        return worn;
    }

    /** What an entity wears, which may be nothing yet. */
    public @NotNull Wearer wearer(@NotNull Entity entity) {
        return forma.get().wearer(entity);
    }

    public boolean exists(@NotNull String model) {
        return forma.get().model(model).isPresent();
    }

    /** Whether a model can play a clip of its own, or one of another model written as {@code model:clip}. */
    public boolean hasClip(@NotNull ShownModel shown, @NotNull String clip) {
        final int separator = clip.indexOf(':');
        final Optional<Model> owner = separator < 0 ? Optional.of(shown.getModel())
                : forma.get().model(clip.substring(0, separator));
        return owner.stream().flatMap(model -> model.getAnimations().keySet().stream())
                .anyMatch(Clips.name(clip)::equalsIgnoreCase);
    }

    private static IllegalStateException missing(String model) {
        return new IllegalStateException("Golem has no model named " + model);
    }
}
