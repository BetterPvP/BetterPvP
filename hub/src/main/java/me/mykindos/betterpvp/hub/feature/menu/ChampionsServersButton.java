package me.mykindos.betterpvp.hub.feature.menu;

import me.mykindos.betterpvp.core.framework.SelectableServerType;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.server.network.NetworkPlayerCountService;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.inventory.item.impl.AbstractItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.jetbrains.annotations.NotNull;

public class ChampionsServersButton extends AbstractItem {

    private final SelectableServerType serverType;
    private final NetworkPlayerCountService networkService;
    private final PlayerTransfer transfer;

    public ChampionsServersButton(NetworkPlayerCountService networkService, SelectableServerType serverType,
                                  PlayerTransfer transfer) {
        this.networkService = networkService;
        this.serverType = serverType;
        this.transfer = transfer;
    }

    @Override
    public ItemProvider getItemProvider() {
        return ItemView.builder().material(Material.PAPER)
                .itemModel(Key.key("minecraft", "diamond_sword"))
                .displayName(Translations.component("hub.menu.server-selector.button.champions.name").color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                .flag(ItemFlag.HIDE_ATTRIBUTES)
                .build();
    }

    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent event) {
        new ServerTypeMenu(networkService, serverType, transfer).show(player);
    }

}
