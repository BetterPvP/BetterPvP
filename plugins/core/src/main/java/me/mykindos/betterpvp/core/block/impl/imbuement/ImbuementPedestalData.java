package me.mykindos.betterpvp.core.block.impl.imbuement;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.block.data.BlockRemovalCause;
import me.mykindos.betterpvp.core.block.data.LoadHandler;
import me.mykindos.betterpvp.core.block.data.RemovalHandler;
import me.mykindos.betterpvp.core.block.data.TickHandler;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipe;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Main coordinator class for ImbuementPedestal functionality.
 * Delegates responsibilities to specialized components.
 */
@RequiredArgsConstructor
@Getter
public class ImbuementPedestalData implements RemovalHandler, LoadHandler, TickHandler {

    private final ItemFactory itemFactory;
    private final ImbuementRecipeRegistry imbuementRecipeRegistry;

    // Component managers
    private final ImbuementPedestalItemManager itemManager;
    private final ImbuementPedestalDisplayManager displayManager;
    private final ImbuementPedestalRecipeExecutor recipeExecutor;

    // The player who was last warned about the current recipe, and until when their next click confirms it
    private @Nullable UUID confirmingPlayer;
    private @Nullable ImbuementRecipe confirmingRecipe;
    private long confirmUntil;

    // Constructor for dependency injection
    public ImbuementPedestalData(@NotNull ItemFactory itemFactory,
                                 @NotNull ImbuementRecipeRegistry imbuementRecipeRegistry) {
        this.itemFactory = itemFactory;
        this.imbuementRecipeRegistry = imbuementRecipeRegistry;

        // Initialize component managers
        this.itemManager = new ImbuementPedestalItemManager(imbuementRecipeRegistry);
        this.displayManager = new ImbuementPedestalDisplayManager();
        this.recipeExecutor = new ImbuementPedestalRecipeExecutor(itemFactory, displayManager);
    }

    /**
     * Adds an item to the pedestal.
     *
     * @param item The item to add
     * @return true if the item was added successfully
     */
    public boolean addItem(@NotNull ItemInstance item) {
        if (itemManager.isFull() || recipeExecutor.isExecutingRecipe()) {
            return false;
        }

        boolean success = itemManager.addItem(item);
        if (success) {
            clearConfirmation();
            // Create flying display entity for the new item
            displayManager.createFlyingItemDisplay(item);
            updateRecipeReadyDisplay();
        }

        return success;
    }

    /**
     * Removes the last item from the pedestal.
     *
     * @return The removed item, or null if the pedestal is empty
     */
    public ItemInstance removeLastItem() {
        if (!itemManager.hasItems() || recipeExecutor.isExecutingRecipe()) {
            return null;
        }

        ItemInstance removedItem = itemManager.removeLastItem();
        if (removedItem != null) {
            clearConfirmation();
            displayManager.removeLastFlyingItem();
            updateRecipeReadyDisplay();
        }

        return removedItem;
    }

    /**
     * Records a click on the current recipe and says whether it confirms it. The first click of a player only arms the
     * confirmation; a second click by the same player on the same recipe within {@code windowMillis} confirms it.
     * Adding or removing an item disarms it.
     *
     * @param player       the player who clicked
     * @param now          the current time in milliseconds
     * @param windowMillis how long the confirmation stays armed
     * @return true if this click confirms the current recipe
     */
    public boolean confirm(@NotNull Player player, long now, long windowMillis) {
        final ImbuementRecipe recipe = itemManager.getCurrentRecipe();
        if (recipe != null && recipe == confirmingRecipe && player.getUniqueId().equals(confirmingPlayer)
                && now <= confirmUntil) {
            clearConfirmation();
            return true;
        }
        confirmingPlayer = player.getUniqueId();
        confirmingRecipe = recipe;
        confirmUntil = now + windowMillis;
        return false;
    }

    private void clearConfirmation() {
        confirmingPlayer = null;
        confirmingRecipe = null;
        confirmUntil = 0L;
    }

    /**
     * Executes the current recipe if available.
     *
     * @param player The player executing the recipe
     * @return true if recipe execution started, false otherwise
     */
    public boolean executeRecipe(@NotNull Player player) {
        if (itemManager.getCurrentRecipe() == null || recipeExecutor.isExecutingRecipe() || !itemManager.hasItems()) {
            return false;
        }

        clearConfirmation();
        boolean success = recipeExecutor.executeRecipe(itemManager.getCurrentRecipe(), player);
        if (success) {
            updateRecipeReadyDisplay();
        } else {
            itemManager.clearAllItems();
        }

        return success;
    }

    /**
     * Updates the recipe ready text display.
     */
    private void updateRecipeReadyDisplay() {
        displayManager.updateRecipeReadyDisplay(
                itemManager.hasRecipe(),
                recipeExecutor.isExecutingRecipe(),
                itemManager.hasItems()
        );
    }

    /**
     * Gets the pedestal location.
     */
    public Location getPedestalLocation() {
        return displayManager.getPedestalLocation();
    }

    /**
     * Sets the pedestal location for display entities.
     */
    public void setPedestalLocation(@NotNull Location location) {
        displayManager.setPedestalLocation(location);
    }

    /**
     * Refreshes all display entities by recreating them.
     */
    public void refreshDisplayEntities() {
        displayManager.refreshDisplayEntities(itemManager.getItems());
        updateRecipeReadyDisplay();
    }

    // Utility methods delegating to item manager
    public int getItemCount() {
        return itemManager.getItemCount();
    }

    public boolean isFull() {
        return itemManager.isFull();
    }

    public boolean hasItems() {
        return itemManager.hasItems();
    }

    @Override
    public void onTick(@NotNull SmartBlockInstance instance) {
        if (recipeExecutor.isExecutingRecipe()) {
            // Update recipe execution and check for completion
            if (recipeExecutor.updateRecipeExecution()) {
                // Recipe execution completed
                recipeExecutor.completeRecipe(itemManager.getCurrentRecipe(), itemManager.getItems());
                itemManager.clearAllItems();
                updateRecipeReadyDisplay();
            }
        } else {
            // Update normal flying item animations
            displayManager.updateFlyingItems();
        }
    }

    @Override
    public void onRemoval(@NotNull SmartBlockInstance instance, @NotNull BlockRemovalCause cause) {
        // Clean up display entities
        displayManager.cleanup();

        // Handle item removal through item manager
        itemManager.onRemoval(instance, cause);

        // Reset recipe executor
        recipeExecutor.reset();
    }

    @Override
    public void onUnload(@NotNull SmartBlockInstance instance) {
        // Clean up display entities
        displayManager.cleanup();

        // Handle item unload through item manager
        itemManager.onUnload(instance);

        // Reset recipe executor
        recipeExecutor.reset();
    }

    @Override
    public void onLoad(@NotNull SmartBlockInstance instance) {
        setPedestalLocation(instance.getLocation());

        // Reinitialize display entities if needed
        displayManager.refreshDisplayEntities(itemManager.getItems());
        updateRecipeReadyDisplay();
    }
}