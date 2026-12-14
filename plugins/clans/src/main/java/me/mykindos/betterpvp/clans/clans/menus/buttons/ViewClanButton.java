package me.mykindos.betterpvp.clans.clans.menus.buttons;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.menus.ClanMenu;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.item.ClickActions;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class ViewClanButton extends SimpleItem {

    private final Clan viewerClan;
    private final Clan clan;
    private final ClientManager clientManager;
    private final Clans clans;

    public ViewClanButton(@NotNull Clan viewerClan, @NotNull Clan clan, @NotNull ClientManager clientManager,
                          @NotNull Clans clans) {
        this(viewerClan, clan, new ArrayList<>(), clientManager, clans);
    }

    public ViewClanButton(@NotNull Clan viewerClan, @NotNull Clan clan, @NotNull List<Component> extraLore,
                          @NotNull ClientManager clientManager, @NotNull Clans clans) {
        super(ItemView.of(clan.getBanner().get()).toBuilder()
                .displayName(Component.text(clan.getName(), NamedTextColor.GREEN))
                .lore(new ArrayList<>(extraLore))
                .lore(Translations.component("clans.menu.clan.button.view-clan.lore.online",
                        Component.text(String.format("%,d", clan.getOnlineMemberCount()), NamedTextColor.WHITE),
                        Component.text(String.format("%,d", clan.getMembers().size()), NamedTextColor.WHITE))
                        .color(NamedTextColor.GRAY))
                .action(ClickActions.ALL, Translations.component("clans.menu.clan.button.view-clan.action"))
                .build());
        this.viewerClan = viewerClan;
        this.clan = clan;
        this.clientManager = clientManager;
        this.clans = clans;
    }

    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent event) {
        new ClanMenu(player, viewerClan, clan, clientManager, clans).show(player);
    }

}