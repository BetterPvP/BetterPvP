package me.mykindos.betterpvp.core.command.commands.qol;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.logging.item.ItemAction;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.impl.ConfirmationMenu;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Singleton
@CustomLog
public class ClearCommand extends Command {

    private final ItemFactory itemFactory;
    private final ItemRegistry registry;
    private final ItemTrail itemTrail;
    private final ClientManager clientManager;

    @Inject
    ClearCommand(ItemFactory itemFactory, ItemRegistry registry, ItemTrail itemTrail, ClientManager clientManager) {
        this.itemFactory = itemFactory;
        this.registry = registry;
        this.itemTrail = itemTrail;
        this.clientManager = clientManager;
    }

    @Override
    public String getName() {
        return "clear";
    }

    @Override
    public String getDescription() {
        return "core.command.clear.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

        if (args.length == 0) {
            doClear(player, player);
        } else if (args.length == 1) {
            Player target = Bukkit.getPlayer(args[0]);
            if (target != null) {
                doClear(player, target);
            }
        } else {
            UtilMessage.message(player, "core.prefix.clear", "core.command.clear.usage");
        }
    }

    private Map<ItemInstance, UUID> getUUIDItems(Player target) {
        final List<ItemInstance> items = itemFactory.fromArray(target.getInventory().getContents());
        final Map<ItemInstance, UUID> map = new HashMap<>();
        for (ItemInstance item : items) {
            if (item == null) continue;
            final Optional<UUIDProperty> uuidCompt = item.getComponent(UUIDProperty.class);
            uuidCompt.ifPresent(uuidProperty -> map.put(item, uuidProperty.getUniqueId()));
        }
        return map;
    }

    private void doClear(Player runner, Player target) {
        Map<ItemInstance, UUID> uuidItems = getUUIDItems(target);
        Component successFeedback = Translations.component("core.command.clear.success",
                Component.text(runner.getName()),
                Component.text(target.getName()));
        if (uuidItems.isEmpty()) {
            target.getInventory().clear();
            clientManager.sendMessageToRank("core.prefix.clear", successFeedback, Rank.TRIAL_MOD);
            return;
        }

        // NOTE: ConfirmationMenu currently requires a String, so we cannot pass a translatable Component here.
        // Key present in bundles: core.command.clear.confirmation_title (intentional skip for now)
        new ConfirmationMenu("Inventory has UUIDItems, confirm clear", (success) -> {
            if (Boolean.TRUE.equals(success)) {
                getUUIDItems(target).forEach((item, uuid) -> {
                    log.info("{} cleared ({}) from {}'s inventory",
                            runner.getName(), uuid, target.getName())
                            .setAction("ITEM_CLEAR")
                            .addClientContext(runner)
                            .addItemContext(registry, item)
                            .addClientContext(target, true)
                            .submit();
                    itemTrail.step(ItemAction.CLEAR, item).by(runner).to(target).record();
                });
                target.getInventory().clear();
                clientManager.sendMessageToRank("core.prefix.clear", successFeedback, Rank.TRIAL_MOD);
            }
        }).show(runner);
    }

    @Override
    public String getArgumentType(int args) {
        if (args == 1) {
            return ArgumentType.PLAYER.name();
        }
        return ArgumentType.NONE.name();
    }
}
