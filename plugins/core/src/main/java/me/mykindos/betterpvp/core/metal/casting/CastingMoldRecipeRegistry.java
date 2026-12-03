package me.mykindos.betterpvp.core.metal.casting;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeRegistry;
import me.mykindos.betterpvp.core.recipe.resolver.RecipeResolver;
import me.mykindos.betterpvp.core.recipe.smelting.Alloy;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registry for managing casting mold recipes.
 * Handles registration and lookup of recipes for different casting mold types.
 */
@CustomLog
@Singleton
public class CastingMoldRecipeRegistry implements RecipeRegistry<CastingMoldRecipe> {
    
    private final Map<NamespacedKey, CastingMoldRecipe> recipes = new HashMap<>();
    private final RecipeResolver<CastingMoldRecipe> resolver = new RecipeResolver<>(this);

    @Inject
    CastingMoldRecipeRegistry(RecipeRegistries registries) {
        registries.register(new NamespacedKey("betterpvp", "casting_mold"), this);
    }

    @Override
    public Optional<CastingMoldRecipe> getRecipe(NamespacedKey key) {
        return Optional.ofNullable(recipes.get(key));
    }

    /**
     * Registers a new casting mold recipe.
     * @param key The key to register the recipe under
     * @param recipe The recipe to register
     */
    public void registerRecipe(NamespacedKey key, @NotNull CastingMoldRecipe recipe) {
        if (recipes.containsKey(key)) {
            log.warn("Recipe with key {} is already registered, overwriting", key).submit();
        }

        recipes.put(key, recipe);
        resolver.invalidate();
        log.info("Registered casting mold recipe for {} requiring {} mB for alloy {}",
                recipe.getBaseMold().getClass().getSimpleName(),
                recipe.getRequiredMillibuckets(),
                recipe.getAlloy().getName()).submit();
    }
    
    /**
     * Finds a casting mold recipe for the given base mold.
     * @param baseMold The base casting mold
     * @return The recipe if found, empty otherwise
     */
    public @NotNull List<CastingMoldRecipe> findRecipes(@NotNull BaseItem baseMold) {
        return recipes.values().stream()
                .filter(recipe -> recipe.matches(baseMold))
                .toList();
    }
    
    /**
     * Checks if a casting mold recipe exists for the given base mold.
     * @param baseMold The base casting mold
     * @return true if a recipe exists, false otherwise
     */
    public boolean hasRecipe(@NotNull BaseItem baseMold) {
        return recipes.values().stream().anyMatch(recipe -> recipe.matches(baseMold));
    }
    
    /**
     * Finds a casting mold recipe that can accept the given alloy.
     * @param baseMold The base casting mold
     * @param alloy The alloy type
     * @return The recipe if found and accepts the alloy, empty otherwise
     */
    public @NotNull Optional<CastingMoldRecipe> findRecipeForAlloy(@NotNull BaseItem baseMold, @NotNull Alloy alloy) {
        return findRecipes(baseMold)
                .stream()
                .filter(recipe -> recipe.acceptsAlloy(alloy))
                .findFirst();
    }
    
    /**
     * Gets all registered casting mold recipes.
     * @return An unmodifiable list of all recipes
     */
    public @NotNull Set<CastingMoldRecipe> getRecipes() {
        return Set.copyOf(recipes.values());
    }

    @Override
    public RecipeResolver<CastingMoldRecipe> getResolver() {
        return resolver;
    }

    /**
     * Gets the count of registered recipes.
     * @return The number of registered recipes
     */
    public int getRecipeCount() {
        return recipes.size();
    }
    
    /**
     * Clears all registered recipes.
     * This method is primarily for testing purposes.
     */
    public void clear() {
        recipes.clear();
        resolver.invalidate();
        log.info("Cleared all casting mold recipes").submit();
    }
} 