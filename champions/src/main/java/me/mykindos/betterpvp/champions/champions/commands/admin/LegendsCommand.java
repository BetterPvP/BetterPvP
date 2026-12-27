package me.mykindos.betterpvp.champions.champions.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.List;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Gives a player one of every legendary and mythic weapon, logging each tracked item it spawns.
 */
@Singleton
@CustomLog
public class LegendsCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;

    @Inject
    public LegendsCommand(ClientManager clientManager, ItemRegistry itemRegistry, ItemFactory itemFactory) {
        super(clientManager, "legends", "champions.command.legends.description");
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
        playerOnly(this::run, target);
    }

    private void run(PlayerInput input) {
        final Player sender = input.player();
        final String targetName = input.get(this.target);
        final Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            UtilMessage.message(sender, "core.prefix.command", "champions.command.legends.invalid-player",
                    Component.text(targetName, NamedTextColor.YELLOW));
            return;
        }
        final List<ItemInstance> legends = itemRegistry.getItems().values().stream()
                .filter(item -> item instanceof WeaponItem)
                .map(itemFactory::create)
                .filter(item -> item.getRarity().isImportant())
                .toList();
        for (ItemInstance item : legends) {
            item.getComponent(UUIDProperty.class).ifPresent(uuidProperty ->
                    log.info("{} spawned and gave ({}) to {}", sender.getName(), uuidProperty.getUniqueId(), target.getName())
                            .setAction("ITEM_SPAWN")
                            .addClientContext(sender)
                            .addClientContext(target, true)
                            .addItemContext(itemRegistry, item)
                            .submit());
            target.getInventory().addItem(item.createItemStack());
        }
    }
}
