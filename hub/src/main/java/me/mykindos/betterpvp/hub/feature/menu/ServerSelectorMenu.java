package me.mykindos.betterpvp.hub.feature.menu;

import me.mykindos.betterpvp.core.framework.ServerTypes;
import me.mykindos.betterpvp.core.framework.net.PlayerTransfer;
import me.mykindos.betterpvp.core.framework.server.network.NetworkPlayerCountService;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;

public class ServerSelectorMenu extends AbstractGui implements Windowed {

    public ServerSelectorMenu(NetworkPlayerCountService networkService, PlayerTransfer transfer) {
        super(9, 3);
        fill(Menu.BACKGROUND_GUI_ITEM, true);

        setItem(11, new ClansServersButton(networkService, ServerTypes.CLANS_CLASSIC, transfer));
        setItem(15, new ChampionsServersButton(networkService, ServerTypes.CHAMPIONS, transfer));
        setItem(22, new HubServersButton(networkService, ServerTypes.HUB, transfer));
    }



    @NotNull
    @Override
    public Component getTitle() {
        return Translations.component("hub.menu.server-selector.title").color(NamedTextColor.DARK_GRAY);
    }

}
