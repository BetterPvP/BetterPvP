package me.mykindos.betterpvp.core.item.command;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.attunement.GuiAttunement;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistribution;
import me.mykindos.betterpvp.core.item.runeslot.RuneSlotDistributionRegistry;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Admin command to attune or unattune items.
 *
 * Usage:
 *   /attune - Opens the attunement GUI
 *   /attune set <true|false> - Set attuned state for held item
 *   /attune toggle - Toggle attuned state for held item
 *   /attune set <true|false> --all - Set attuned state for all items in inventory
 *   /attune toggle --all - Toggle attuned state for all items in inventory
 *   /attune sockets <n> - Attune held item and give it exactly n rune sockets (0 to the most an item can hold),
 *                         keeping its socketed runes and augments; refused if n is below how many are socketed
 *   /attune sockets <n> --all - Do the same for every socketable item in inventory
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

        // A bad socket count is the same for every item, so refuse it once up front
        if (commandArgs[0].equalsIgnoreCase("sockets")
                && (commandArgs.length < 2 || parseSockets(commandArgs[1]) == null)) {
            UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.sockets.usage",
                    RuneSlotDistribution.MAX_SOCKETS);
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
            case "sockets" -> {
                return setSockets(player, instance, purity, args, slot);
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

    /**
     * Attunes an item and gives it an exact number of rune sockets, keeping the runes and augments already in them.
     * The socket count in {@code args[1]} has already been checked.
     *
     * @return true if the item was changed
     */
    private boolean setSockets(Player player, ItemInstance instance, PurityComponent purity, String[] args, int slot) {
        final boolean held = slot == -1;
        final int requested = parseSockets(args[1]);

        final Optional<SocketableContainerComponent> containerOpt =
                instance.getComponent(SocketableContainerComponent.class);
        if (containerOpt.isEmpty()) {
            if (held) {
                UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.sockets.no_sockets");
            }
            return false;
        }

        final SocketableContainerComponent container = containerOpt.get();
        final int sockets = Math.min(requested, RuneSlotDistribution.MAX_SOCKETS);
        final int filled = container.getSocketables().size() + container.getUnknownRunes().size();
        if (sockets < filled) {
            if (held) {
                UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.sockets.too_few", filled);
            }
            return false;
        }

        final SocketableContainerComponent newContainer = new SocketableContainerComponent(
                sockets,
                Math.max(container.getMaxSockets(), sockets),
                container.getSocketables(),
                container.getUnknownRunes());
        final ItemInstance newInstance = instance.withComponent(purity.withAttuned(true)).withComponent(newContainer);

        if (held) {
            player.getInventory().setItemInMainHand(newInstance.createItemStack());
            if (sockets < requested) {
                UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.sockets.clamped",
                        RuneSlotDistribution.MAX_SOCKETS);
            }
            UtilMessage.message(player, "core.prefix.attunement", "core.command.attune.sockets.success", sockets);
        } else {
            player.getInventory().setItem(slot, newInstance.createItemStack());
        }
        return true;
    }

    /**
     * @return the socket count, or null if it isn't a whole number of at least zero
     */
    private static Integer parseSockets(String arg) {
        try {
            final int sockets = Integer.parseInt(arg);
            return sockets < 0 ? null : sockets;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        final List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("set", "toggle", "sockets"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
            options.addAll(List.of("true", "false"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("sockets")) {
            IntStream.rangeClosed(0, RuneSlotDistribution.MAX_SOCKETS).mapToObj(String::valueOf).forEach(options::add);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("toggle")
                || args.length == 3 && !args[0].equalsIgnoreCase("toggle")) {
            options.add("--all");
        }
        final String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase();
        options.removeIf(option -> !option.startsWith(typed));
        return options;
    }
}
