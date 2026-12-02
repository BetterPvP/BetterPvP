package me.mykindos.betterpvp.core.item.command;

import io.papermc.paper.persistence.PersistentDataContainerView;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

@Singleton
public class MockItemCommand extends Command {

    private final ItemFactory itemFactory;
    private final ItemRegistry registry;

    @Inject
    MockItemCommand(ItemFactory itemFactory, ItemRegistry registry) {
        this.itemFactory = itemFactory;
        this.registry = registry;
    }

    @Override
    public String getName() {
        return "mockitem";
    }

    @Override
    public String getDescription() {
        return "core.command.mock-item.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length != 1) {
            UtilMessage.message(player, "core.prefix.mock", "core.command.mockitem.usage");
            return;
        }

        final ItemStack mainHand = player.getEquipment().getItemInMainHand();
        if (mainHand.getType().isAir()) {
            UtilMessage.message(player, "core.prefix.mock", "core.command.mockitem.holding_item");
            return;
        }

        BaseItem baseItem = registry.getItem(args[0]);
        if (baseItem == null) {
            final @NotNull Map<NamespacedKey, BaseItem> options = registry.getItemsByKey(args[0]);
            if (options.isEmpty()) {
                UtilMessage.message(player, "core.prefix.command", "core.command.mockitem.invalid_item", net.kyori.adventure.text.Component.text(args[0]));
                return;
            }

            if (options.size() > 1) {
                UtilMessage.message(player, "core.prefix.command", "core.command.mockitem.too_many_matches", net.kyori.adventure.text.Component.text(args[0]));
                return;
            }

            final Map.Entry<NamespacedKey, BaseItem> entry = options.entrySet().iterator().next();
            baseItem = entry.getValue();
        }

        final ItemInstance newInstance = itemFactory.create(baseItem);
        final PersistentDataContainerView pdc = newInstance.getItemStack().getPersistentDataContainer();

        final ItemMeta meta = mainHand.getItemMeta();
        pdc.copyTo(meta.getPersistentDataContainer(), true);
        mainHand.setItemMeta(meta);
        player.getInventory().setItemInMainHand(mainHand);
        UtilMessage.message(player, "core.prefix.mock", "core.command.mockitem.success",
                net.kyori.adventure.text.Component.text(registry.getKey(baseItem).toString(), net.kyori.adventure.text.format.NamedTextColor.YELLOW));
    }
}
