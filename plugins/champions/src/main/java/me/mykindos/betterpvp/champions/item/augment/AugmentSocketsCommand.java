package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Staff edits of the augments socketed in the held item, without crystals or the Imbuement Pedestal:
 * <ul>
 *     <li>{@code /augmentsockets add <augment> [tier] [count]}: sockets copies of a tier into free sockets</li>
 *     <li>{@code /augmentsockets remove <augment> [tier]}: takes the last copy of the augment out</li>
 *     <li>{@code /augmentsockets clear}: takes every augment out, leaving runes and gems</li>
 * </ul>
 * The item must already have sockets; {@code /attune sockets <n>} sets how many. Adding checks only that the augment
 * fits the kind of item and that there are free sockets, so staff can set up items the pedestal would refuse.
 */
@Singleton
@CustomLog
public class AugmentSocketsCommand extends Command {

    private static final String PREFIX = "core.prefix.command";

    private final SkillAugmentRegistry registry;
    private final ItemFactory itemFactory;

    @Inject
    AugmentSocketsCommand(SkillAugmentRegistry registry, ItemFactory itemFactory) {
        this.registry = registry;
        this.itemFactory = itemFactory;
    }

    @Override
    public String getName() {
        return "augmentsockets";
    }

    @Override
    public String getDescription() {
        return "champions.command.augmentsockets.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length < 1) {
            usage(player);
            return;
        }
        final String action = args[0].toLowerCase(Locale.ROOT);
        if (!action.equals("add") && !action.equals("remove") && !action.equals("clear")) {
            usage(player);
            return;
        }

        final ItemStack held = player.getInventory().getItemInMainHand();
        final Optional<ItemInstance> instance = held.getType().isAir()
                ? Optional.empty()
                : itemFactory.fromItemStack(held);
        if (instance.isEmpty()) {
            UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.no-item");
            return;
        }
        final Optional<SocketableContainerComponent> container =
                instance.get().getComponent(SocketableContainerComponent.class);
        if (container.isEmpty() || container.get().getSockets() == 0) {
            UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.no-sockets");
            return;
        }

        switch (action) {
            case "add" -> add(player, instance.get(), container.get(), args);
            case "remove" -> remove(player, instance.get(), container.get(), args);
            default -> clear(player, instance.get(), container.get());
        }
    }

    private void add(Player player, ItemInstance instance, SocketableContainerComponent container, String[] args) {
        final SkillAugmentTier tier = tierArgument(player, args);
        if (tier == null) {
            return;
        }
        final Integer count = args.length >= 4 ? positive(args[3]) : Integer.valueOf(1);
        if (count == null) {
            usage(player);
            return;
        }
        if (!tier.canApply(instance)) {
            UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.does-not-fit",
                    tier.getSocketedName().color(NamedTextColor.YELLOW));
            return;
        }
        if (container.getAvailablesockets() < count) {
            UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.no-room",
                    Component.text(Math.max(0, container.getAvailablesockets()), NamedTextColor.YELLOW));
            return;
        }

        final List<Socketable> socketables = new ArrayList<>(container.getSocketables());
        IntStream.range(0, count).forEach(i -> socketables.add(tier));
        save(player, instance, container, socketables);
        UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.added",
                Component.text(count, NamedTextColor.GREEN), tier.getSocketedName().color(NamedTextColor.YELLOW));
        if (!tier.getAugment().isImplemented()) {
            UtilMessage.message(player, PREFIX, "champions.command.augments.unimplemented",
                    tier.getAugment().displayName().color(NamedTextColor.YELLOW));
        }
    }

    private void remove(Player player, ItemInstance instance, SocketableContainerComponent container, String[] args) {
        final SkillAugment augment = augmentArgument(player, args);
        if (augment == null) {
            return;
        }
        Integer tier = null;
        if (args.length >= 3) {
            tier = positive(args[2]);
            if (tier == null || tier > augment.getFormerTiers()) {
                invalidTier(player, augment, args[2]);
                return;
            }
            tier = augment.clampTier(tier);
        }

        final List<Socketable> socketables = new ArrayList<>(container.getSocketables());
        for (int i = socketables.size() - 1; i >= 0; i--) {
            if (socketables.get(i) instanceof SkillAugmentTier socketed && socketed.getAugment() == augment
                    && (tier == null || socketed.getTier() == tier)) {
                socketables.remove(i);
                save(player, instance, container, socketables);
                UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.removed",
                        socketed.getSocketedName().color(NamedTextColor.YELLOW));
                return;
            }
        }
        UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.not-socketed",
                augment.displayName().color(NamedTextColor.YELLOW));
    }

    private void clear(Player player, ItemInstance instance, SocketableContainerComponent container) {
        final List<Socketable> kept = container.getSocketables().stream()
                .filter(socketable -> !(socketable instanceof SkillAugmentTier))
                .toList();
        final int removed = container.getSocketables().size() - kept.size();
        save(player, instance, container, kept);
        UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.cleared",
                Component.text(removed, NamedTextColor.GREEN));
    }

    private void save(Player player, ItemInstance instance, SocketableContainerComponent container,
                      List<Socketable> socketables) {
        final SocketableContainerComponent edited = new SocketableContainerComponent(container.getSockets(),
                container.getMaxSockets(), socketables, container.getUnknownRunes());
        player.getInventory().setItemInMainHand(instance.withComponent(edited).createItemStack());
        log.info("{} edited the augments socketed in their held item", player.getName())
                .setAction("AUGMENT_SOCKETS_EDIT")
                .addClientContext(player)
                .submit();
    }

    /**
     * @return the tier named by the arguments ({@code args[2]}, I if left out), or null after telling the player what
     * is wrong
     */
    private @Nullable SkillAugmentTier tierArgument(Player player, String[] args) {
        final SkillAugment augment = augmentArgument(player, args);
        if (augment == null) {
            return null;
        }
        int tier = 1;
        if (args.length >= 3) {
            final Integer parsed = positive(args[2]);
            if (parsed == null || parsed > augment.getFormerTiers()) {
                invalidTier(player, augment, args[2]);
                return null;
            }
            tier = augment.clampTier(parsed);
        }
        final Optional<SkillAugmentTier> found = registry.getTier(augment.socketableKey(tier));
        if (found.isEmpty()) {
            invalidTier(player, augment, Integer.toString(tier));
            return null;
        }
        return found.get();
    }

    private @Nullable SkillAugment augmentArgument(Player player, String[] args) {
        if (args.length < 2) {
            usage(player);
            return null;
        }
        final Optional<SkillAugment> augment = registry.getAugment(args[1]);
        if (augment.isEmpty()) {
            UtilMessage.message(player, PREFIX, "champions.command.augments.invalid-augment",
                    Component.text(args[1], NamedTextColor.YELLOW));
            return null;
        }
        return augment.get();
    }

    private void invalidTier(Player player, SkillAugment augment, String typed) {
        UtilMessage.message(player, PREFIX, "champions.command.augmentsockets.invalid-tier",
                Component.text(typed, NamedTextColor.YELLOW), augment.displayName().color(NamedTextColor.YELLOW),
                Component.text(augment.getTiers(), NamedTextColor.GREEN));
    }

    private void usage(Player player) {
        UtilMessage.message(player, PREFIX,
                Translations.component("champions.command.augmentsockets.usage").color(NamedTextColor.GREEN));
    }

    private static @Nullable Integer positive(@NotNull String arg) {
        try {
            final int value = Integer.parseInt(arg);
            return value >= 1 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public String getArgumentType(int arg) {
        return ArgumentType.NONE.name();
    }

    @Override
    public List<String> processTabComplete(CommandSender sender, String[] args) {
        final String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            return List.of("add", "remove", "clear").stream().filter(option -> option.startsWith(typed)).toList();
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("clear")) {
            return registry.getAugments().stream()
                    .map(SkillAugment::getId)
                    .filter(id -> id.startsWith(typed))
                    .toList();
        }
        if (args.length == 3 && !args[0].equalsIgnoreCase("clear")) {
            return registry.getAugment(args[1])
                    .map(augment -> IntStream.rangeClosed(1, augment.getTiers()).mapToObj(Integer::toString).toList())
                    .orElse(List.of());
        }
        return List.of();
    }
}
