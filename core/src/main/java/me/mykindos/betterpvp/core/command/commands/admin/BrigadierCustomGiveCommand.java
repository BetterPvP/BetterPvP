package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Singleton
@CustomLog
public class BrigadierCustomGiveCommand extends BrigadierCommand {

    private final CommandArgument<PlayerSelectorArgumentResolver> players = CommandArgument.of("players", ArgumentTypes::players);
    private final CommandArgument<BaseItem> item = CommandArgument.of("item", BPvPArgumentTypes::customItemType);
    private final CommandArgument<Integer> amount = CommandArgument.of("amount", () -> IntegerArgumentType.integer(1, 64));

    private final ItemFactory itemFactory;
    private final ItemRegistry itemRegistry;
    @Inject
    public BrigadierCustomGiveCommand(ClientManager clientManager, ItemFactory itemFactory, ItemRegistry itemRegistry) {
        super(clientManager, "give", "core.command.custom-give.description");
        this.itemFactory = itemFactory;
        this.itemRegistry = itemRegistry;
        anySender(this::giveOne, players, item);
        anySender(this::giveAmount, players, item, amount);
    }

    private void giveOne(CommandInput input) throws CommandSyntaxException {
        final Player player = getPlayerFromSender(input.context());
        final List<Player> targets = input.get(players).resolve(input.context().getSource());
        final BaseItem item = input.get(this.item);
        doGive(player, targets, item, 1);
    }

    private void giveAmount(CommandInput input) throws CommandSyntaxException {
        final Player player = getPlayerFromSender(input.context());
        final List<Player> targets = input.get(players).resolve(input.context().getSource());
        final BaseItem item = input.get(this.item);
        final Integer amount = input.get(this.amount);
        doGive(player, targets, item, amount);
    }

    private void doGive(final @NotNull Player giver, final @NotNull List<Player> targets, final @NotNull BaseItem baseItem, final int amount) {
        for (Player target : targets) {
            int toGive = amount;
            while (toGive > 0) {
                final ItemInstance instance = itemFactory.create(baseItem);
                final ItemStack itemStack = instance.createItemStack();
                final int stackSize = itemStack.getMaxStackSize();
                int giveAmount = Math.min(toGive, stackSize);
                itemStack.setAmount(giveAmount);
                UtilItem.insert(target, itemStack);

                // Give Uncommon+ rarities a UUID
                if (instance.getRarity().isImportant()) {
                    Optional<UUIDProperty> component = instance.getComponent(UUIDProperty.class);
                    component.ifPresent(uuidProperty ->
                            log.info("{} spawned and gave ({}) to {}", giver.getName(), uuidProperty.getUniqueId(), target.getName())
                                    .setAction("ITEM_SPAWN")
                                    .addClientContext(giver)
                                    .addClientContext(target, true)
                                    .addItemContext(itemRegistry, instance)
                                    .submit());
                }

                toGive -= giveAmount;
            }
        }
        doFeedback(giver, targets, baseItem, amount);
    }

    private void doFeedback(final @NotNull Player giver, final @NotNull List<Player> targets, final @NotNull BaseItem item, final int amount) {
        Component message;
        final NamespacedKey key = Objects.requireNonNull(itemRegistry.getKey(item));
        if (targets.size() <= 3 && !targets.isEmpty()) {
            List<String> names = targets.stream()
                    .map(target -> "<yellow>" + target.getName() + "</yellow>")
                    .toList();
            message = UtilMessage.deserialize("<yellow>%s</yellow> gave %s [<green>%s</green>] x<green>%s</green>",
                    giver.getName(), UtilFormat.getConjunctiveString(names), key.toString(), amount);

        } else {
            message = UtilMessage.deserialize("<yellow>%s</yellow> gave <green>%s</green> players [<green>%s</green>] x<green>%s</green>",
                    giver.getName(), targets.size(), key.toString(), amount);
        }
        clientManager.sendMessageToRank("Core", message, Rank.HELPER);
    }
}
