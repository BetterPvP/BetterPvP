package me.mykindos.betterpvp.champions.champions.commands.admin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.annotations.WithReflection;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

@Singleton
@WithReflection
@CustomLog
public class LegendsCommand extends Command {

    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;
    private final ItemTrail itemTrail;

    @Inject
    LegendsCommand(ItemRegistry itemRegistry, ItemFactory itemFactory, ItemTrail itemTrail) {
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
        this.itemTrail = itemTrail;
    }

    @Singleton
    @Override
    public String getName() {
        return "legends";
    }

    @Override
    public String getDescription() {
        return "champions.command.legends.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length < 1) {
            UtilMessage.message(player, "core.prefix.command", getUsage());
            return;
        }

        Player target = Bukkit.getPlayer(args[0]);

        if (target == null) {
            UtilMessage.message(player, "core.prefix.command", "champions.command.legends.invalid-player", Component.text(args[0], NamedTextColor.YELLOW));
            return;
        }

        final List<ItemInstance> legends = itemRegistry.getItems().values().stream()
                .filter(item -> item instanceof WeaponItem)
                .map(itemFactory::create)
                .filter(item -> item.getRarity().isImportant())
                .toList();

        for (ItemInstance item : legends) {
            ItemStack itemStack = item.createItemStack();

            item.getComponent(UUIDProperty.class).ifPresent(uuidProperty -> {
                UUID uuid = uuidProperty.getUniqueId();
                log.info("{} spawned and gave ({}) to {}", player.getName(), uuid, target.getName())
                        .setAction("ITEM_SPAWN")
                        .addClientContext(player)
                        .addClientContext(target, true)
                        .addItemContext(itemRegistry, item)
                        .submit();
                itemTrail.step(ItemAction.SPAWN, item).by(player).to(target).record();
            });

            target.getInventory().addItem(itemStack);
        }
        }

    public Component getUsage() {
        return Translations.component("champions.command.legends.usage").color(NamedTextColor.GREEN);
    }

    @Override
    public String getArgumentType(int arg) {
        if (arg == 1) {
            return ArgumentType.PLAYER.name();
        }
        return ArgumentType.NONE.name();
    }

}
