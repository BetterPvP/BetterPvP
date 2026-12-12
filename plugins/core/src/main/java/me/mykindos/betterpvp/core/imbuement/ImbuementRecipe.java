package me.mykindos.betterpvp.core.imbuement;

import lombok.Getter;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.Recipe;
import me.mykindos.betterpvp.core.recipe.RecipeAccess;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Abstract base class for imbuement recipes.
 * Provides common functionality while allowing specialized implementations for different recipe types.
 */
@Getter
public abstract class ImbuementRecipe implements Recipe<ImbuementRecipeResult> {

    protected final @NotNull ItemFactory itemFactory;

    private final RecipeAccess access = new RecipeAccess();

    /**
     * Creates a new imbuement recipe.
     * @param itemFactory The item factory for item operations
     */
    protected ImbuementRecipe(@NotNull ItemFactory itemFactory) {
        this.itemFactory = itemFactory;
    }

    /** Called once by {@link ImbuementRecipeRegistry} when it registers this recipe. */
    public void bind(@NotNull NamespacedKey key, @NotNull ItemAccessService accessService) {
        access.bind(key, accessService);
    }

    @Override
    public boolean canCraft(@Nullable Player player) {
        return access.allows(player, previewResult().getPrimaryBaseItem());
    }

    @Override
    public @NotNull RecipeType getType() {
        return RecipeType.IMBUEMENT;
    }

    @Override
    public @NotNull List<Integer> consumeIngredients(@NotNull Map<Integer, ItemInstance> ingredients, @NotNull ItemFactory itemFactory) {
        List<Integer> consumedSlots = new ArrayList<>();

        for (Map.Entry<Integer, ItemInstance> entry : new HashMap<>(ingredients).entrySet()) {
            if (entry.getValue() != null) {
                ingredients.remove(entry.getKey());
                consumedSlots.add(entry.getKey());
            }
        }

        return consumedSlots;
    }
}
