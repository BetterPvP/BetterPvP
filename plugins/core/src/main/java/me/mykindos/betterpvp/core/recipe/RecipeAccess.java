package me.mykindos.betterpvp.core.recipe;

import me.mykindos.betterpvp.core.access.AccessScope;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.BaseItem;
import net.kyori.adventure.key.Key;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A recipe's registration: the key its registry gave it, and the access service that decides who may craft it. The
 * registry binds both when it registers the recipe, since a recipe only reaches a player through its registry.
 */
public final class RecipeAccess {

    private NamespacedKey key;
    private ItemAccessService service;

    /**
     * Binds the recipe to its registration. A recipe is registered once, so a second bind fails rather than quietly
     * moving the recipe to another key.
     */
    public void bind(@NotNull NamespacedKey key, @NotNull ItemAccessService service) {
        if (this.key != null) {
            throw new IllegalStateException("Recipe " + this.key + " is already registered, and can't be registered "
                    + "again as " + key);
        }
        this.key = key;
        this.service = service;
    }

    public @Nullable NamespacedKey key() {
        return key;
    }

    /**
     * Whether {@code player} may craft {@code result}. A player of {@code null} means no one is crafting, which is
     * always allowed. A recipe that was never registered fails here, since it has no key to check against.
     */
    public boolean allows(@Nullable Player player, @NotNull BaseItem result) {
        if (player == null) {
            return true;
        }
        if (key == null) {
            throw new IllegalStateException("A recipe for " + result.getClass().getSimpleName()
                    + " was used before it was registered");
        }
        return service.isAllowed(player, result, Key.key(key.namespace(), key.getKey()), AccessScope.CRAFT);
    }
}
