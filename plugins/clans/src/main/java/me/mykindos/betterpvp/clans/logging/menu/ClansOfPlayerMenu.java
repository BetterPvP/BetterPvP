package me.mykindos.betterpvp.clans.logging.menu;

import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.repository.ClanHistoryStore;
import me.mykindos.betterpvp.clans.logging.button.ClanButton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.inventory.gui.AbstractPagedGui;
import me.mykindos.betterpvp.core.inventory.gui.SlotElement;
import me.mykindos.betterpvp.core.inventory.gui.structure.Markers;
import me.mykindos.betterpvp.core.inventory.gui.structure.Structure;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.logging.menu.button.RefreshButton;
import me.mykindos.betterpvp.core.logging.menu.button.type.IRefreshButton;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import me.mykindos.betterpvp.core.menu.button.PageBackwardButton;
import me.mykindos.betterpvp.core.menu.button.PageForwardButton;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@CustomLog
public class ClansOfPlayerMenu extends AbstractPagedGui<Item> implements Windowed {

    private final Client client;
    private final ClanManager clanManager;
    private final ClientManager clientManager;
    private final ClanHistoryStore history;
    private final Windowed previous;

    public ClansOfPlayerMenu(Client client, ClanManager clanManager, ClientManager clientManager,
                             ClanHistoryStore history, Windowed previous) {
        super(9, 4, false, new Structure(
                "# # # # # # # # #",
                "# x x x x x x x #",
                "# x x x x x x x #",
                "# # # < - > # # R")
                .addIngredient('x', Markers.CONTENT_LIST_SLOT_HORIZONTAL)
                .addIngredient('#', Menu.BACKGROUND_ITEM)
                .addIngredient('<', new PageBackwardButton())
                .addIngredient('-', new BackButton(previous))
                .addIngredient('>', new PageForwardButton())
                .addIngredient('R', new RefreshButton<>())
        );
        this.client = client;
        this.clanManager = clanManager;
        this.clientManager = clientManager;
        this.history = history;
        this.previous = previous;

        if (getItem(8, 3) instanceof IRefreshButton refreshButton) {
            refreshButton.setRefresh(this::refresh);
        }
        setContent(List.of(new SimpleItem(ItemView.builder()
                .material(Material.PAPER)
                .displayName(Translations.component("clans.menu.loading.name"))
                .build())
        ));
        refresh();
    }

    private CompletableFuture<Boolean> refresh() {
        CompletableFuture<List<Item>> future = new CompletableFuture<>();
        future.completeAsync(() -> {
            Map<Long, String> clans = history.getClansByPlayer(client.getUniqueId());
            return clans.keySet().stream()
                    .map(clanID -> new ClanButton(clans.get(clanID), clanID,
                            clanManager, clientManager, this))
                    .map(Item.class::cast).toList();
        });
        future = future.exceptionally((throwable -> {
            log.error("Error loading Clans Of Player", throwable).submit();
            return List.of(new SimpleItem(ItemView.builder()
                    .material(Material.BARRIER)
                    .displayName(Translations.component("clans.menu.error.name"))
                    .lore(Translations.component("clans.menu.error.lore").color(NamedTextColor.GRAY))
                    .build()));
        }));
        return future.thenApply(logs -> {
            setContent(logs);
            return true;
        });
    }

    @Override
    public @NotNull Component getTitle() {
        return Translations.component("clans.menu.clans-of-player.title", Component.text(client.getName()));
    }

    @Override
    public void bake() {
        int contentSize = getContentListSlots().length;

        List<List<SlotElement>> pages = new ArrayList<>();
        List<SlotElement> page = new ArrayList<>(contentSize);

        for (Item item : content) {
            page.add(new SlotElement.ItemSlotElement(item));

            if (page.size() >= contentSize) {
                pages.add(page);
                page = new ArrayList<>(contentSize);
            }
        }

        if (!page.isEmpty()) {
            pages.add(page);
        }

        this.pages = pages;
        update();
    }
}
