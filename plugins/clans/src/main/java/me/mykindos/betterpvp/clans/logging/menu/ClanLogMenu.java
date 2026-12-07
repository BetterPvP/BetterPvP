package me.mykindos.betterpvp.clans.logging.menu;

import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventRecord;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventStore;
import me.mykindos.betterpvp.clans.logging.ClanEventLine;
import me.mykindos.betterpvp.core.framework.BPvPPlugin;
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
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** A clan's log: its newest events and those other clans' changes named it in, newest first, a page at a time. */
@CustomLog
public class ClanLogMenu extends AbstractPagedGui<Item> implements Windowed {

    /** How many of the newest events the log reads. Older ones stay in the table for staff to query. */
    public static final int SHOWN = 504;

    private final String clanName;
    private final long clan;
    private final ClanEventStore events;
    private final BPvPPlugin plugin;

    public ClanLogMenu(@NotNull String clanName, long clan, @NotNull ClanEventStore events, @NotNull BPvPPlugin plugin,
                       @Nullable Windowed previous) {
        super(9, 5, false, new Structure(
                "# # # # # # # # #",
                "# x x x x x x x #",
                "# x x x x x x x #",
                "# x x x x x x x #",
                "# # # < - > # # R")
                .addIngredient('x', Markers.CONTENT_LIST_SLOT_HORIZONTAL)
                .addIngredient('#', Menu.BACKGROUND_ITEM)
                .addIngredient('<', new PageBackwardButton())
                .addIngredient('-', new BackButton(previous))
                .addIngredient('>', new PageForwardButton())
                .addIngredient('R', new RefreshButton<>()));
        this.clanName = clanName;
        this.clan = clan;
        this.events = events;
        this.plugin = plugin;

        if (getItem(8, 4) instanceof IRefreshButton refreshButton) {
            refreshButton.setRefresh(this::refresh);
        }
        setContent(List.of(new SimpleItem(ItemView.builder()
                .material(Material.PAPER)
                .displayName(Translations.component("clans.menu.loading.name"))
                .build())));
        refresh();
    }

    private CompletableFuture<Boolean> refresh() {
        final CompletableFuture<Boolean> shown = new CompletableFuture<>();
        events.recent(clan, SHOWN)
                .thenApply(found -> found.stream().map(ClanLogMenu::item).toList())
                .exceptionally(ex -> {
                    log.error("Failed to load the log of clan {}", clan, ex).submit();
                    return List.of(new SimpleItem(ItemView.builder()
                            .material(Material.BARRIER)
                            .displayName(Translations.component("clans.menu.error.name"))
                            .lore(Translations.component("clans.menu.error.lore").color(NamedTextColor.GRAY))
                            .build()));
                })
                // Windows are built on the main thread, and content set from another thread while one opens never reaches it
                .thenAccept(items -> UtilServer.runTask(plugin, () -> {
                    setContent(items);
                    shown.complete(true);
                }));
        return shown;
    }

    static @NotNull Item item(@NotNull ClanEventRecord event) {
        final long age = System.currentTimeMillis() - event.getOccurred();
        return new SimpleItem(ItemView.builder()
                .material(Material.PAPER)
                .displayName(ClanEventLine.line(event))
                .lore(Translations.component("clans.log.kill.relative-time", Component.text(UtilTime.getTime(age, 2)))
                        .color(NamedTextColor.WHITE))
                .lore(Component.text(UtilTime.getDateTime(event.getOccurred()), NamedTextColor.GRAY))
                .build());
    }

    @Override
    public @NotNull Component getTitle() {
        return Translations.component("clans.menu.clan-log.title", Component.text(clanName));
    }

    @Override
    public void bake() {
        final int contentSize = getContentListSlots().length;
        final List<List<SlotElement>> pages = new ArrayList<>();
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
