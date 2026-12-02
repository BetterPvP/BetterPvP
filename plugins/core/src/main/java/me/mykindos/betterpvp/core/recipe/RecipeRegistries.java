package me.mykindos.betterpvp.core.recipe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.recipe.resolver.RecipeResolver;
import org.bukkit.NamespacedKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Singleton
@CustomLog
public class RecipeRegistries implements RecipeRegistry<Recipe<?>> {

    private final Map<NamespacedKey, RecipeRegistry<?>> registries = new HashMap<>();
    private final RecipeResolver<Recipe<?>> resolver = new RecipeResolver<>(this);

    @Inject
    RecipeRegistries() {
    }

    public void register(NamespacedKey key, RecipeRegistry<?> registry) {
        registries.put(key, registry);
        log.info("Registered recipe registry: {}", registry.getClass().getSimpleName()).submit();
    }

    public Set<RecipeRegistry<?>> getChildren() {
        return Set.copyOf(registries.values());
    }

    /** Each registry under the key it was registered with. */
    public Map<NamespacedKey, RecipeRegistry<?>> getRegistries() {
        return Map.copyOf(registries);
    }

    @Override
    public void registerRecipe(NamespacedKey key, Recipe<?> recipe) {
        throw new UnsupportedOperationException("Cannot register recipes to this registry");
    }

    public Optional<Recipe<?>> getRecipe(NamespacedKey key) {
        for (RecipeRegistry<?> registry : registries.values()) {
            Optional<? extends Recipe<?>> recipe = registry.getRecipe(key);
            if (recipe.isPresent()) {
                return Optional.of(recipe.get());
            }
        }
        return Optional.empty();
    }

    @Override
    public Collection<Recipe<?>> getRecipes() {
        List<Recipe<?>> recipes = new ArrayList<>();
        for (RecipeRegistry<?> registry : registries.values()) {
            recipes.addAll(registry.getRecipes());
        }
        return Collections.unmodifiableList(recipes);
    }

    @Override
    public RecipeResolver<Recipe<?>> getResolver() {
        return resolver;
    }
}
