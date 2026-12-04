package me.mykindos.betterpvp.core.block.impl.imbuement;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.block.data.DataHolder;
import me.mykindos.betterpvp.core.block.data.SmartBlockDataSerializer;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.imbuement.SocketableImbuementRecipe;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import me.mykindos.betterpvp.core.block.custom.FurnitureBlock;
import me.mykindos.betterpvp.core.block.custom.FurnitureShape;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

@Singleton
public class ImbuementPedestal extends SmartBlock implements FurnitureBlock, DataHolder<ImbuementPedestalData> {

    private static final FurnitureShape SHAPE = FurnitureShape.builder()
            .model(Key.key("betterpvp", "furniture/brazier_stone_short_purple"))
            .scale(new Vector3f(0.5f, 0.5f, 0.5f))
            .barriers(FurnitureShape.offsets("0,0..1,0"))
            .light(new Vector(0, 2, 0), 15)
            .hardness(5)
            .sounds(Material.STONE)
            .build();

    /** How long the second right-click that confirms a warned socketing may take. */
    private static final long CONFIRM_WINDOW_MILLIS = 10_000L;

    private final ItemFactory itemFactory;
    private final ImbuementRecipeRegistry imbuementRecipeRegistry;
    private final ImbuementPedestalDataSerializer dataSerializer;

    @Inject
    ImbuementPedestal(ItemFactory itemFactory, ImbuementRecipeRegistry imbuementRecipeRegistry) {
        super("imbuement_pedestal", "Imbuement Pedestal");
        this.itemFactory = itemFactory;
        this.imbuementRecipeRegistry = imbuementRecipeRegistry;
        this.dataSerializer = new ImbuementPedestalDataSerializer(itemFactory, imbuementRecipeRegistry);
    }

    @Override
    public Class<ImbuementPedestalData> getDataType() {
        return ImbuementPedestalData.class;
    }

    @Override
    public SmartBlockDataSerializer<ImbuementPedestalData> getDataSerializer() {
        return dataSerializer;
    }

    @Override
    public ImbuementPedestalData createDefaultData() {
        return new ImbuementPedestalData(itemFactory, imbuementRecipeRegistry);
    }

    @Override
    public boolean handleClick(@NotNull SmartBlockInstance blockInstance, @NotNull Player player, @NotNull Action action) {
        final ImbuementPedestalData data = Objects.requireNonNull(blockInstance.getData());

        // Set pedestal location if not already set
        if (data.getPedestalLocation() == null) {
            data.setPedestalLocation(blockInstance.getLocation());
            data.refreshDisplayEntities();
        }

        // Handle item removal (left-click)
        if (action.isLeftClick()) {
            return handleItemRemoval(data, player);
        }

        // Only handle right-clicks for placement and execution
        if (!action.isRightClick()) {
            return false;
        }

        final ItemStack itemInHand = player.getEquipment().getItemInMainHand();

        // Handle empty hand clicks - try to execute recipe
        if (itemInHand.getType().isAir()) {
            return handleRecipeExecution(data, player);
        }

        // Handle item placement if player has an item
        final Optional<ItemInstance> itemOpt = itemFactory.fromItemStack(itemInHand);
        return itemOpt.filter(itemInstance -> handleItemPlacement(data, player, itemInHand, itemInstance)).isPresent();
    }

    /**
     * Handles recipe execution when player right-clicks with empty hand.
     */
    private boolean handleRecipeExecution(@NotNull ImbuementPedestalData data, @NotNull Player player) {
        if (data.getItemManager().getCurrentRecipe() == null) {
            if (data.hasItems()) {
                new SoundEffect(Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f).play(player);
            } else {
                new SoundEffect(Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f).play(player);
            }
            return false;
        }

        if (data.getRecipeExecutor().isExecutingRecipe()) {
            new SoundEffect(Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f).play(player);
            return false;
        }

        // A socketable that warns before socketing (such as an Augment Crystal) needs a second click to confirm
        if (data.getItemManager().getCurrentRecipe() instanceof SocketableImbuementRecipe socketRecipe) {
            final List<Component> warning = socketRecipe.getSocketableItem().getSocketable().getSocketWarning();
            if (!warning.isEmpty() && !data.confirm(player, System.currentTimeMillis(), CONFIRM_WINDOW_MILLIS)) {
                for (Component line : warning) {
                    UtilMessage.message(player, "core.prefix.imbuement", line.colorIfAbsent(NamedTextColor.YELLOW));
                }
                UtilMessage.message(player, "core.prefix.imbuement",
                        Translations.component("core.block.imbuement.socket.confirm").color(NamedTextColor.GRAY));
                new SoundEffect(Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f).play(player);
                return true;
            }
        }

        // Execute the recipe
        if (data.executeRecipe(player)) {
            return true;
        }

        return false;
    }

    /**
     * Handles removing items from the pedestal.
     */
    private boolean handleItemRemoval(@NotNull ImbuementPedestalData data, @NotNull Player player) {
        if (!data.hasItems()) {
            new SoundEffect(Sound.BLOCK_ANVIL_BREAK, 0.5f, 0.5f).play(player);
            return false;
        }

        // Can't remove items during recipe execution
        if (data.getRecipeExecutor().isExecutingRecipe()) {
            new SoundEffect(Sound.BLOCK_ANVIL_BREAK, 0.5f, 0.5f).play(player);
            return false;
        }

        ItemInstance removedItem = data.removeLastItem();
        if (removedItem != null) {
            // Give the item back to the player
            ItemStack itemStack = removedItem.createItemStack();
            UtilItem.insert(player, itemStack);
            new SoundEffect(Sound.BLOCK_ANVIL_HIT, 0.8f, 1.0f).play(player);
            return true;
        }

        return false;
    }

    /**
     * Handles placing items on the pedestal.
     */
    private boolean handleItemPlacement(@NotNull ImbuementPedestalData data, @NotNull Player player,
                                        @NotNull ItemStack itemInHand, @NotNull ItemInstance itemInstance) {
        // Check if pedestal is full
        if (data.isFull()) {
            UtilMessage.message(player, "core.prefix.imbuement", Translations.component("core.block.imbuement.full").color(NamedTextColor.RED));
            new SoundEffect(Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f).play(player);
            return false;
        }

        // Check if recipe is being executed
        if (data.getRecipeExecutor().isExecutingRecipe()) {
            new SoundEffect(Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f).play(player);
            return false;
        }

        boolean isSocketable = itemInstance.getBaseItem() instanceof SocketableItem;
        boolean isAttunedWithSockets = itemInstance.getComponent(PurityComponent.class).map(PurityComponent::isAttuned).orElse(false)
                && itemInstance.getComponent(SocketableContainerComponent.class).map(runeContainer -> runeContainer.getSockets() > 0).orElse(false);

        if (!isSocketable && !isAttunedWithSockets) {
            UtilMessage.message(player, "core.prefix.imbuement", Translations.component("core.block.imbuement.invalid_item").color(NamedTextColor.RED));
            new SoundEffect(Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f).play(player);
            return false;
        }

        // A socket takes one socketable, so only one is taken from a stack
        final ItemInstance placed;
        final ItemStack leftInHand;
        if (isSocketable && itemInHand.getAmount() > 1) {
            final ItemStack single = itemInHand.clone();
            single.setAmount(1);
            final Optional<ItemInstance> singleOpt = itemFactory.fromItemStack(single);
            if (singleOpt.isEmpty()) {
                return false;
            }
            placed = singleOpt.get();
            leftInHand = itemInHand.clone();
            leftInHand.setAmount(itemInHand.getAmount() - 1);
        } else {
            placed = itemInstance;
            leftInHand = ItemStack.empty();
        }

        // Add the item to the pedestal
        if (data.addItem(placed)) {
            // Remove the item from player's hand
            player.getEquipment().setItemInMainHand(leftInHand);
            new SoundEffect(Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.5f, 1.5f).play(player);

            // Say why a socketable and an item don't socket, such as a full item or a conflicting augment
            if (!data.getItemManager().hasRecipe()) {
                final Component refusal = SocketableImbuementRecipe.refusal(data.getItemManager().getItems());
                if (refusal != null) {
                    UtilMessage.message(player, "core.prefix.imbuement", refusal.colorIfAbsent(NamedTextColor.RED));
                    new SoundEffect(Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f).play(player);
                }
            }
            return true;
        }

        return false;
    }


    @Override
    public @NotNull String getBlockId() {
        return "imbuement_pedestal";
    }

    @Override
    public @NotNull FurnitureShape getShape() {
        return SHAPE;
    }
} 