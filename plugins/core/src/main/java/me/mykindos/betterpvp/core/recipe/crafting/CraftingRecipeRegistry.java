package me.mykindos.betterpvp.core.recipe.crafting;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.recipe.RecipeRegistries;
import me.mykindos.betterpvp.core.recipe.RecipeRegistry;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import me.mykindos.betterpvp.core.recipe.minecraft.MinecraftCraftingRecipeAdapter;
import me.mykindos.betterpvp.core.recipe.resolver.RecipeResolver;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registry for managing all recipes in the system.
 * Handles registration, lookup, and matching of recipes.
 */
@CustomLog
@Singleton
public class CraftingRecipeRegistry implements RecipeRegistry<CraftingRecipe> {

    private final RecipeResolver<CraftingRecipe> resolver;
    private final MinecraftCraftingRecipeAdapter minecraftAdapter;
    private final ItemAccessService accessService;
    private final Map<NamespacedKey, CraftingRecipe> craftingRecipes = new HashMap<>();

    @Inject
    CraftingRecipeRegistry(RecipeRegistries registries, MinecraftCraftingRecipeAdapter minecraftAdapter,
                           ItemAccessService accessService) {
        this.resolver = new RecipeResolver<>(this);
        this.minecraftAdapter = minecraftAdapter;
        this.accessService = accessService;
        registries.register(new NamespacedKey("betterpvp", "crafting"), this);
    }

    /**
     * Converts every vanilla Bukkit recipe into our custom format. Must run after every module's
     * {@code ItemLoader.load(...)} has registered its {@link me.mykindos.betterpvp.core.item.FallbackItem}
     * overrides — otherwise recipes referencing those materials pin to transient {@code VanillaItem}
     * instances and never match real custom items at craft time. Core schedules this via
     * {@code Bukkit.getScheduler().runTask} so it fires on the tick after all plugins have enabled.
     */
    public void registerMinecraftDefaults() {
        final Map<NamespacedKey, CraftingRecipe> defaults = new HashMap<>();
        minecraftAdapter.registerDefaults(defaults);
        // Vanilla recipes are crafted like our own, so they need their access bound too.
        defaults.forEach((key, recipe) -> {
            bindAccess(key, recipe);
            craftingRecipes.put(key, recipe);
        });
        resolver.invalidate();
    }

    @Override
    public Optional<CraftingRecipe> getRecipe(NamespacedKey key) {
        return Optional.ofNullable(craftingRecipes.get(key));
    }

    @Override
    public RecipeResolver<CraftingRecipe> getResolver() {
        return resolver;
    }

    @Override
    public void clearRecipe(NamespacedKey key) {
        if (craftingRecipes.remove(key) != null) {
            resolver.invalidate();
            log.info("Cleared recipe: {}", key).submit();
        } else {
            log.warn("No recipe found with key {}, cannot clear", key).submit();
        }
    }

    /**
     * Registers a new recipe.
     * @param key The key to register the recipe under
     * @param craftingRecipe The recipe to register
     */
    public void registerRecipe(@NotNull NamespacedKey key, @NotNull CraftingRecipe craftingRecipe) {
        if (craftingRecipes.containsKey(key)) {
            log.warn("Recipe with key {} is already registered, overwriting", key).submit();
        }

        bindAccess(key, craftingRecipe);
        craftingRecipes.put(key, craftingRecipe);
        resolver.invalidate();
        log.info("Registered recipe: {}", key).submit();
    }

    // Store the key on the recipe so canCraft can delegate to ItemAccessService.
    private void bindAccess(@NotNull NamespacedKey key, @NotNull CraftingRecipe craftingRecipe) {
        if (craftingRecipe instanceof ShapedCraftingRecipe shaped) {
            shaped.bind(key, accessService);
        } else if (craftingRecipe instanceof ShapelessCraftingRecipe shapeless) {
            shapeless.bind(key, accessService);
        }
    }

    /**
     * Gets all registered recipes.
     * 
     * @return An unmodifiable set of all recipes
     */
    @NotNull
    public Set<CraftingRecipe> getRecipes() {
        return Set.copyOf(craftingRecipes.values());
    }

    /**
     * Finds the first recipe that matches the provided items.
     * 
     * @param items The items to match against
     * @param type The type of recipe to match (or null for any type)
     * @return The first matching recipe, or empty if none match
     */
    @NotNull
    public Optional<CraftingRecipe> findMatchingRecipe(@NotNull Map<Integer, ItemStack> items, @Nullable RecipeType type) {
        // First check custom recipes
        for (CraftingRecipe craftingRecipe : craftingRecipes.values()) {
            if (type != null && craftingRecipe.getType() != type) {
                continue;
            }
            
            if (craftingRecipe.matches(items)) {
                return Optional.of(craftingRecipe);
            }
        }
        
        return Optional.empty();
    }
}