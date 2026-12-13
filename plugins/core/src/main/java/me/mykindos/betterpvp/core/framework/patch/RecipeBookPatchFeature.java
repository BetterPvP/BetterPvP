package me.mykindos.betterpvp.core.framework.patch;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;

/**
 * Keeps the vanilla recipe book closed.
 */
public final class RecipeBookPatchFeature extends BaseFeature {

    @Inject
    RecipeBookPatchFeature(RecipeBookPatch recipeBookPatch) {
        listen(recipeBookPatch);
    }
}
