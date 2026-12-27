package me.mykindos.betterpvp.core.item.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.persistence.PersistentDataContainerView;
import java.util.Map;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /mockitem <item>} turns the held item into the named base item by copying that item's data onto it, keeping
 * the held item's look.
 */
@Singleton
public class MockItemCommand extends BrigadierCommand {

    private final CommandArgument<String> item;

    private final ItemFactory itemFactory;
    private final ItemRegistry registry;

    @Inject
    public MockItemCommand(ClientManager clientManager, ItemFactory itemFactory, ItemRegistry registry) {
        super(clientManager, "mockitem", "core.command.mock-item.description");
        this.itemFactory = itemFactory;
        this.registry = registry;
        // A namespaced key has a colon, which a single word cannot hold
        this.item = CommandArgument.of("item", StringArgumentType::greedyString)
                .suggests(source -> registry.getItems().keySet().stream()
                        .map(NamespacedKey::toString));
        playerOnly(input -> mock(input.player(), input.get(item)), item);
    }

    private void mock(Player player, String name) {
        final ItemStack mainHand = player.getEquipment().getItemInMainHand();
        if (mainHand.getType().isAir()) {
            UtilMessage.message(player, "core.prefix.mock", "core.command.mockitem.holding_item");
            return;
        }
        final BaseItem baseItem = resolve(player, name);
        if (baseItem == null) {
            return;
        }
        final ItemInstance newInstance = itemFactory.create(baseItem);
        final PersistentDataContainerView pdc = newInstance.getItemStack().getPersistentDataContainer();
        final ItemMeta meta = mainHand.getItemMeta();
        pdc.copyTo(meta.getPersistentDataContainer(), true);
        mainHand.setItemMeta(meta);
        player.getInventory().setItemInMainHand(mainHand);
        UtilMessage.message(player, "core.prefix.mock", "core.command.mockitem.success",
                Component.text(registry.getKey(baseItem).toString(), NamedTextColor.YELLOW));
    }

    /**
     * Finds the base item a full key or a bare key names, telling the player when it names none or several.
     */
    private @Nullable BaseItem resolve(Player player, String name) {
        final BaseItem exact = registry.getItem(name);
        if (exact != null) {
            return exact;
        }
        final Map<NamespacedKey, BaseItem> options = registry.getItemsByKey(name);
        if (options.isEmpty()) {
            UtilMessage.message(player, "core.prefix.command", "core.command.mockitem.invalid_item", Component.text(name));
            return null;
        }
        if (options.size() > 1) {
            UtilMessage.message(player, "core.prefix.command", "core.command.mockitem.too_many_matches", Component.text(name));
            return null;
        }
        return options.values().iterator().next();
    }
}
