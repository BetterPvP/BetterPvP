package me.mykindos.betterpvp.core.framework.patch;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Keeps the vanilla recipe book closed.
 */
public final class RecipeBookPatchFeature implements Feature {

    private final List<Listener> listeners;

    @Inject
    RecipeBookPatchFeature(RecipeBookPatch recipeBookPatch) {
        this.listeners = List.of(recipeBookPatch);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }
}
