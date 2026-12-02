package me.mykindos.betterpvp.clans.clans.transport;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.delayedactions.events.ClanCoreTeleportEvent;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.inventory.item.impl.controlitem.ControlItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.Resources;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.item.ClickActions;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;

import static me.mykindos.betterpvp.clans.clans.core.ClanCore.CORE_BLOCK;

public class CoreTransportButton extends ControlItem<ClanTravelHubMenu> {

    private final Clan clan;
    private final ClientManager clientManager;

    public CoreTransportButton(Clan clan, ClientManager clientManager) {
        this.clientManager = clientManager;
        this.clan = clan;
    }

    @Override
    public ItemProvider getItemProvider(ClanTravelHubMenu menu) {
        ItemView.ItemViewBuilder provider = ItemView.builder()
                .material(CORE_BLOCK)
                .itemModel(Key.key("betterpvp", "menu/gui/waystone/button"))
                .displayName(Translations.component("clans.menu.travel-hub.button.core.name").color(NamedTextColor.GOLD)
                        .appendSpace().append(Component.text(clan.getName(), NamedTextColor.AQUA, TextDecoration.BOLD)))
                .action(ClickActions.LEFT, Translations.component("clans.menu.travel-hub.button.transport.action.teleport"));
        if (menu.isPressed(this)) {
            provider.itemModel(Key.key("betterpvp", "menu/gui/waystone/button_selected"));
        }
        return provider.build();
    }

    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent inventoryClickEvent) {
        if (!clickType.isLeftClick()) {
            return;
        }

        if (!clan.getCore().isSet()) {
            UtilMessage.message(player, "clans.prefix", "clans.core.not-set");
            return;
        }

        getGui().beginTeleport(this, () -> {
            final Client client = clientManager.search().online(player);
            UtilServer.callEvent(new ClanCoreTeleportEvent(player, () -> clan.getCore().teleport(player, client, true)));
            player.closeInventory();
        });
    }
}
