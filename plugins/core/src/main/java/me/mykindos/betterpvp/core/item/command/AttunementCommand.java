package me.mykindos.betterpvp.core.item.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.attunement.GuiAttunement;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/**
 * Admin command to attune or unattune items.
 *
 * Usage:
 *   /attune - Opens the attunement GUI
 *   /attune set <true|false> - Set attuned state for held item
 *   /attune toggle - Toggle attuned state for held item
 *   /attune set <true|false> --all - Set attuned state for all items in inventory
 *   /attune toggle --all - Toggle attuned state for all items in inventory
 *
 * Permission: Admin only
 */
@Singleton
public class AttunementCommand extends Command {

    private final ItemFactory itemFactory;
    private final RuneSlotDistributionRegistry runeSlotRegistry;

    @Inject
    AttunementCommand(ItemFactory itemFactory, RuneSlotDistributionRegistry runeSlotRegistry) {
        this.itemFactory = itemFactory;
        this.runeSlotRegistry = runeSlotRegistry;
    }

    @Override
    public String getName() {
        return "attune";
    }

    @Override
    public String getDescription() {
        return "core.command.attunement.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        // No args -> open attunement menu
        if (args.length == 0) {
            GuiAttunement gui = new GuiAttunement(player, itemFactory, runeSlotRegistry);
            gui.show(player);
            return;
        }

        // Check for --all flag
        boolean processAll = args[args.length - 1].equalsIgnoreCase("--all");
        String[] commandArgs = processAll ? java.util.Arrays.copyOf(args, args.length - 1) : args;

        // Validate we have a subcommand after removing --all
        if (commandArgs.length == 0) {
            UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.usage");
            return;
        }

        if (processAll) {
            // Process all items in inventory
            processAllItems(player, commandArgs);
        } else {
            // Process held item only
            ItemStack heldItem = player.getInventory().getItemInMainHand();
            if (heldItem.getType().isAir()) {
                UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.holding_item");
                return;
            }
            processItem(player, heldItem, commandArgs, -1);
        }
    }

    /**
     * Process all items in the player's inventory
     */
    private void processAllItems(Player player, String[] args) {
        int processedCount = 0;
        ItemStack[] contents = player.getInventory().getContents();

        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item != null && !item.getType().isAir()) {
                if (processItem(player, item, args, i)) {
                    processedCount++;
                }
            }
        }

        if (processedCount == 0) {
            UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.no_purity_found");
        } else {
            UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.processed", processedCount);
        }
    }

    /**
     * Process a single item and optionally update inventory slot
     *
     * @param player The player
     * @param item The item to process
     * @param args Command arguments
     * @param slot The inventory slot to update, or -1 for main hand
     * @return true if item was processed successfully
     */
    private boolean processItem(Player player, ItemStack item, String[] args, int slot) {
        // Convert to ItemInstance
        Optional<ItemInstance> instanceOpt = itemFactory.fromItemStack(item);
        if (instanceOpt.isEmpty()) {
            if (slot == -1) {
                UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.read_error");
            }
            return false;
        }

        ItemInstance instance = instanceOpt.get();

        // Check for PurityComponent
        Optional<PurityComponent> purityOpt = instance.getComponent(PurityComponent.class);
        if (purityOpt.isEmpty()) {
            if (slot == -1) {
                UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.no_purity");
            }
            return false;
        }

        PurityComponent purity = purityOpt.get();

        // Parse subcommand
        boolean newAttunedState;
        String subcommand = args[0].toLowerCase();
        switch (subcommand) {
            case "toggle" -> {
                newAttunedState = !purity.isAttuned();
            }
            case "set" -> {
                if (args.length < 2) {
                    UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.set.usage");
                    return false;
                }
                newAttunedState = Boolean.parseBoolean(args[1]);
            }
            default -> {
                UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.unknown_subcommand");
                return false;
            }
        }

        // Update purity component
        PurityComponent newPurity = purity.withAttuned(newAttunedState);
        ItemInstance newInstance = instance.withComponent(newPurity);

        // Replace item in inventory
        if (slot == -1) {
            player.getInventory().setItemInMainHand(newInstance.createItemStack());
            String state = newAttunedState ? "attuned" : "unattuned";
            UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.success",
                    Translations.component("core.command.attune.state." + state).color(net.kyori.adventure.text.format.NamedTextColor.YELLOW));
        } else {
            player.getInventory().setItem(slot, newInstance.createItemStack());
        }

        return true;
    }
}
