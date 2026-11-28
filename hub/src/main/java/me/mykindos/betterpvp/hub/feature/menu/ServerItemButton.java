package me.mykindos.betterpvp.hub.feature.menu;

import me.mykindos.betterpvp.core.framework.ClansServerType;
import me.mykindos.betterpvp.core.framework.ServerType;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.server.network.NetworkPlayerCountService;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.inventory.item.impl.AbstractItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.Map;

public class ServerItemButton extends AbstractItem {

    private final String serverName;
    private final ServerType serverType;
    private final NetworkPlayerCountService networkService;
    private final PlayerTransfer transfer;

    public ServerItemButton(String serverName, NetworkPlayerCountService networkService, ServerType serverType,
                            PlayerTransfer transfer) {
        this.serverName = serverName;
        this.networkService = networkService;
        this.serverType = serverType;
        this.transfer = transfer;
    }

    @Override
    public ItemProvider getItemProvider() {
        final Map<String, Integer> counts = networkService.getServerPlayerCounts();
        final boolean online = counts.containsKey(serverName);
        final String displayName = formatServerName(serverName);

        ItemView.ItemViewBuilder builder = ItemView.builder()
                .material(online ? Material.GREEN_CONCRETE : Material.RED_CONCRETE)
                .displayName(Component.text(displayName, online ? NamedTextColor.GREEN : NamedTextColor.RED))
                .lore(Component.empty());

        if (serverType instanceof ClansServerType clansServerType) {
            final int squadSize = clansServerType.getSquadSize();
            builder = builder.lore(Translations.component("hub.menu.server-selector.button.server.lore.clan-size").color(NamedTextColor.GRAY).append(Component.text(" ").append(Component.text(squadSize, NamedTextColor.YELLOW))));
        }

        if (online) {
            final int playerCount = counts.getOrDefault(serverName, 0);
            builder = builder.lore(Translations.component("hub.menu.server-selector.button.server.lore.players").color(NamedTextColor.GRAY).append(Component.text(" ").append(Component.text(playerCount, NamedTextColor.GREEN))));
        }

        builder = builder.lore(Component.empty());
        return builder.build();
    }

    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent event) {
        final Map<String, Integer> counts = networkService.getServerPlayerCounts();
        if (!counts.containsKey(serverName)) {
            SoundEffect.WRONG_ACTION.play(player);
            return;
        }
        transfer.transfer(player, serverName);
    }

    private static String formatServerName(String raw) {
        final String[] parts = raw.split("-");
        final StringBuilder sb = new StringBuilder();
        for (final String part : parts) {
            if (!sb.isEmpty()) {
                sb.append('-');
            }
            if (!part.isEmpty()) {
                final String lower = part.toLowerCase(Locale.ROOT);
                sb.append(Character.toUpperCase(lower.charAt(0))).append(lower.substring(1));
            }
        }
        return sb.toString();
    }
}
