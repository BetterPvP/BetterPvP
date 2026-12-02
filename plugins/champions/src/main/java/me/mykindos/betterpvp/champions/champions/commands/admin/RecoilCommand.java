package me.mykindos.betterpvp.champions.champions.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.augments.RecoilAugmentItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Spike (CLANS-225): sockets the Recoil Augment straight into the held axe, adding a socket if it has none free, so
 * the override can be tested without attuning an axe and using the Imbuement Pedestal.
 */
@Singleton
public class RecoilCommand extends Command {

    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;

    @Inject
    RecoilCommand(ItemRegistry itemRegistry, ItemFactory itemFactory) {
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
    }

    @Override
    public String getName() {
        return "recoil";
    }

    @Override
    public String getDescription() {
        return "champions.command.recoil.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        final Socketable augment = itemRegistry.getItemByClass(RecoilAugmentItem.class).getSocketable();
        final ItemStack hand = player.getInventory().getItemInMainHand();
        final Optional<ItemInstance> held = hand.getType().isAir() ? Optional.empty() : itemFactory.fromItemStack(hand);
        if (held.isEmpty() || !augment.canApply(held.get())) {
            UtilMessage.message(player, "core.prefix.command", "champions.command.recoil.not-axe");
            return;
        }

        final ItemInstance item = held.get();
        final SocketableContainerComponent container = item.getComponent(SocketableContainerComponent.class)
                .orElseGet(SocketableContainerComponent::new);
        if (container.getSocketables().stream().anyMatch(s -> s.getKey().equals(augment.getKey()))) {
            UtilMessage.message(player, "core.prefix.command", "champions.command.recoil.already");
            return;
        }

        final List<Socketable> socketed = new ArrayList<>(container.getSocketables());
        socketed.add(augment);
        final int sockets = Math.max(container.getSockets(), socketed.size() + container.getUnknownRunes().size());
        final int maxSockets = Math.max(container.getMaxSockets(), sockets);
        final ItemInstance result = item.withComponent(
                new SocketableContainerComponent(sockets, maxSockets, socketed, container.getUnknownRunes()));
        player.getInventory().setItemInMainHand(result.createItemStack());
        UtilMessage.message(player, "core.prefix.command", "champions.command.recoil.done");
    }

    @Override
    public String getArgumentType(int arg) {
        return ArgumentType.NONE.name();
    }
}
