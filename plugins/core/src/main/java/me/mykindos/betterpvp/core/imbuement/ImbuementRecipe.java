package me.mykindos.betterpvp.core.imbuement;

import lombok.Getter;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.recipe.Recipe;
import me.mykindos.betterpvp.core.recipe.RecipeAccess;
import me.mykindos.betterpvp.core.recipe.RecipeType;
import net.kyori.adventure.text.Component;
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

    /**
     * Makes the item this recipe gives for the items actually placed on the pedestal. Recipes whose result depends
     * on those items, such as socketing or a random reroll, override this; the rest give {@link #createResult()}.
     *
     * @param placedItems the items on the pedestal, which this recipe matched
     * @return the live result
     */
    public @NotNull ItemInstance createResult(@NotNull List<ItemInstance> placedItems) {
        return createResult().getPrimaryResult();
    }

    /**
     * Lines the pedestal shows before it runs this recipe on {@code placedItems}, such as a warning that something is
     * used up for good or the odds of a random result. When there are any, the player has to click a second time to
     * confirm.
     *
     * @param placedItems the items on the pedestal, which this recipe matched
     * @return the lines to show, or an empty list to run the recipe on the first click
     */
    public @NotNull List<Component> getConfirmation(@NotNull List<ItemInstance> placedItems) {
        return List.of();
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
