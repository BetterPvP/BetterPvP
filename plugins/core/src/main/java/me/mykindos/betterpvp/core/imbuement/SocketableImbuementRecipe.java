package me.mykindos.betterpvp.core.imbuement;

import com.google.common.base.Preconditions;
import lombok.Getter;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.recipe.RecipeIngredient;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Specialized imbuement recipe for applying runes to items.
 * Dynamically matches any rune + compatible item combination.
 */
@Getter
public class SocketableImbuementRecipe extends ImbuementRecipe {

    private final BaseItem baseItem;
    private final SocketableItem socketableItem;

    /**
     * Creates a new rune imbuement recipe.
     * @param itemFactory The item factory for item operations
     */
    public SocketableImbuementRecipe(@NotNull ItemFactory itemFactory, BaseItem baseItem, SocketableItem socketable) {
        super(itemFactory);
        final Optional<SocketableContainerComponent> containerOpt = baseItem.getComponent(SocketableContainerComponent.class);
        Preconditions.checkArgument(containerOpt.isPresent(), "Base item must have a rune container component");
        Preconditions.checkArgument(socketable.getSocketable().canApply(baseItem), "Rune cannot be applied to base item");
        this.baseItem = baseItem;
        this.socketableItem = socketable;
    }

    /**
     * The item with the socketable in its one socket. It skips the pedestal's checks, so it can be shown even while
     * the socketable refuses this item, which {@link #isListed()} reports.
     */
    @Override
    public @NotNull ImbuementRecipeResult previewResult() {
        return new ImbuementRecipeResult(applyRuneToItem(itemFactory.createPreview(baseItem)
                .withComponent(new SocketableContainerComponent(1, 1))));
    }

    @Override
    public @NotNull ImbuementRecipeResult createResult() {
        return new ImbuementRecipeResult(applyRuneToItem(itemFactory.create(baseItem)
                .withComponent(new SocketableContainerComponent(1, 1))));
    }

    /**
     * Hidden while the socketable refuses this item even with nothing else socketed, such as an augment that changes
     * none of its skills or isn't in the game yet. Recipes stay registered for every pair the socketable fits,
     * because a refusal can lift later: skills load after augments register, and augments reload.
     */
    @Override
    public boolean isListed() {
        final Socketable socketable = socketableItem.getSocketable();
        return socketable.getStandaloneRefusal() == null && socketable.getSocketRefusal(baseItem, List.of()) == null;
    }

    /**
     * Applies the rune to the given items and returns the resulting target item.
     * Used by the imbuement pedestal executor to materialize the actual crafted result
     * based on the specific input items provided.
     *
     * @param items The items used in the recipe (should contain 1 rune + 1 target)
     * @return The target item with the rune applied
     */
    public @NotNull ItemInstance applyRuneToItems(@NotNull List<ItemInstance> items) {
        SocketableData socketableData = extractRuneData(items);
        if (socketableData == null) {
            throw new IllegalArgumentException("Invalid rune recipe items");
        }

        return applyRuneToItem(socketableData.targetItem);
    }

    @Override
    public @NotNull ItemInstance createResult(@NotNull List<ItemInstance> placedItems) {
        return applyRuneToItems(placedItems);
    }

    /**
     * The socketable's own warning, such as an Augment Crystal saying it is used up for good.
     */
    @Override
    public @NotNull List<Component> getConfirmation(@NotNull List<ItemInstance> placedItems) {
        return socketableItem.getSocketable().getSocketWarning();
    }

    @Override
    public boolean matches(@NotNull Map<Integer, ItemStack> items) {
        List<ItemInstance> itemInstances = new ArrayList<>();
        for (ItemStack stack : items.values()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }

            itemFactory.fromItemStack(stack).ifPresent(itemInstances::add);
        }

        return matches(itemInstances);
    }

    /**
     * Whether these items, as read from the pedestal, are this recipe: its socketable and one item that can take it.
     *
     * @param items the items on the pedestal
     * @return true if socketing them is allowed
     */
    public boolean matches(@NotNull List<ItemInstance> items) {
        if (items.size() != 2) {
            return false;
        }

        SocketableData socketableData = extractRuneData(items);
        return socketableData != null;
    }

    private SocketableData extractRuneData(@NotNull List<ItemInstance> items) {
        ItemInstance runeItemInstance = null;
        ItemInstance targetItemInstance = null;

        for (ItemInstance item : items) {
            if (item == null) continue;
            ItemStack stack = item.createItemStack();

            if (item.getBaseItem() == socketableItem) {
                if (runeItemInstance != null) {
                    return null;
                }
                if (stack.getAmount() != 1) {
                    return null;
                }
                runeItemInstance = item;
            } else if (item.getBaseItem() == baseItem) {
                if (targetItemInstance != null) {
                    return null;
                }
                if (stack.getAmount() != 1) {
                    return null;
                }
                targetItemInstance = item;
            }
        }

        if (runeItemInstance == null || targetItemInstance == null) {
            return null;
        }

        if (check(socketableItem.getSocketable(), targetItemInstance) != Check.ACCEPTED) {
            return null;
        }

        return new SocketableData(socketableItem.getSocketable(), runeItemInstance, targetItemInstance);
    }

    /**
     * Why {@code socketable} can't be socketed into {@code target} at the pedestal, as a message for the player.
     *
     * @return a localised reason, or null if the pair makes a valid socketing recipe
     */
    public static @Nullable Component refusal(@NotNull Socketable socketable, @NotNull ItemInstance target) {
        return switch (check(socketable, target)) {
            case ACCEPTED -> null;
            case WRONG_ITEM -> Translations.component("core.block.imbuement.socket.wrong_item",
                    socketable.getDisplayName());
            case NO_FREE_SOCKET -> Translations.component("core.block.imbuement.socket.no_free_socket");
            case DUPLICATE -> Translations.component("core.block.imbuement.socket.duplicate",
                    socketable.getSocketedName());
            case REFUSED -> socketable.getSocketRefusal(target, socketed(target));
        };
    }

    /**
     * Why the items on a pedestal don't socket, when they are one socketable and one item with sockets that it can't
     * join. Other combinations, such as a single item or the ingredients of another recipe, give no reason.
     *
     * @param items the items on the pedestal
     * @return a localised reason, or null if there is nothing to tell the player
     */
    public static @Nullable Component refusal(@NotNull List<ItemInstance> items) {
        if (items.size() != 2) {
            return null;
        }
        SocketableItem socketableItem = null;
        ItemInstance target = null;
        for (ItemInstance item : items) {
            if (item == null) {
                return null;
            }
            if (item.getBaseItem() instanceof SocketableItem socketable && socketableItem == null) {
                socketableItem = socketable;
            } else {
                target = item;
            }
        }
        if (socketableItem == null || target == null
                || target.getComponent(SocketableContainerComponent.class).isEmpty()) {
            return null;
        }
        return refusal(socketableItem.getSocketable(), target);
    }

    private static Check check(@NotNull Socketable socketable, @NotNull ItemInstance target) {
        if (!socketable.canApply(target)) {
            return Check.WRONG_ITEM;
        }

        Optional<SocketableContainerComponent> containerOpt = target.getComponent(SocketableContainerComponent.class);
        if (containerOpt.isEmpty() || !containerOpt.get().hasAvailableSockets()) {
            return Check.NO_FREE_SOCKET;
        }

        if (!socketable.allowsDuplicates() && containerOpt.get().hasRune(socketable)) {
            return Check.DUPLICATE;
        }

        if (socketable.getSocketRefusal(target, containerOpt.get().getSocketables()) != null) {
            return Check.REFUSED;
        }
        return Check.ACCEPTED;
    }

    private static List<Socketable> socketed(@NotNull ItemInstance target) {
        return target.getComponent(SocketableContainerComponent.class)
                .map(SocketableContainerComponent::getSocketables)
                .orElse(List.of());
    }

    private enum Check {
        ACCEPTED, WRONG_ITEM, NO_FREE_SOCKET, DUPLICATE, REFUSED
    }

    private ItemInstance applyRuneToItem(@NotNull ItemInstance targetItem) {
        Optional<SocketableContainerComponent> containerOpt = targetItem.getComponent(SocketableContainerComponent.class);
        if (containerOpt.isEmpty()) {
            throw new IllegalArgumentException("Target item does not have a rune container component");
        }

        SocketableContainerComponent existing = containerOpt.get();

        if (!existing.hasAvailableSockets()) {
            throw new IllegalArgumentException("Target item's rune container is full");
        }

        List<Socketable> newSocketables = new ArrayList<>(existing.getSocketables());
        newSocketables.add(socketableItem.getSocketable());
        SocketableContainerComponent newContainer = new SocketableContainerComponent(
                existing.getSockets(),
                existing.getMaxSockets(),
                newSocketables,
                existing.getUnknownRunes()
        );

        return targetItem.withComponent(newContainer);
    }

    @Override
    public @NotNull Map<Integer, RecipeIngredient> getIngredients() {
        return Map.of(
                0, new RecipeIngredient(socketableItem, 1),
                1, new RecipeIngredient(baseItem, 1)
        );
    }

    private static class SocketableData {
        final Socketable socketable;
        final ItemInstance socketableItem;
        final ItemInstance targetItem;

        SocketableData(Socketable socketable, ItemInstance socketableItem, ItemInstance targetItem) {
            this.socketable = socketable;
            this.socketableItem = socketableItem;
            this.targetItem = targetItem;
        }
    }
}
