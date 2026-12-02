package me.mykindos.betterpvp.core.logging.menu.button;

import lombok.CustomLog;
import lombok.Setter;
import me.mykindos.betterpvp.core.inventory.gui.Gui;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.inventory.item.impl.controlitem.ControlItem;
import me.mykindos.betterpvp.core.logging.menu.button.type.IRefreshButton;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

@CustomLog
public class RefreshButton<G extends Gui> extends ControlItem<G> implements IRefreshButton {

    @Setter
    private Supplier<CompletableFuture<Boolean>> refresh;
    private boolean isRefreshing = false;

    public RefreshButton() {
        this.refresh = null;
    }

    public RefreshButton(Supplier<CompletableFuture<Boolean>> reload) {
        this.refresh = reload;
    }

    @Override
    public ItemProvider getItemProvider(G gui) {
        ItemView.ItemViewBuilder itemViewBuilder = ItemView.builder();
        if (isRefreshing) {
            itemViewBuilder
                    .displayName(Translations.component("core.menu.log.button.refresh.reloading.name").color(NamedTextColor.RED))
                    .material(Material.REDSTONE_BLOCK);
        } else {
            itemViewBuilder
                    .displayName(Translations.component("core.menu.log.button.refresh.name").color(NamedTextColor.GREEN))
                    .lore(Translations.component("core.menu.log.button.refresh.lore"))
                    .material(Material.EMERALD_BLOCK);
        }

        return itemViewBuilder.build();
    }

    /**
     * A method called if the {@link ItemStack} associated to this {@link Item}
     * has been clicked by a player.
     *
     * @param clickType The {@link ClickType} the {@link Player} performed.
     * @param player    The {@link Player} who clicked on the {@link ItemStack}.
     * @param event     The {@link InventoryClickEvent} associated with this click.
     */
    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent event) {
        this.isRefreshing = true;
        // Redraws on the thread that completes the refresh, which is the main thread for log menus
        CompletableFuture<Boolean> future = refresh.get().whenComplete(((aBoolean, throwable) -> {
            if (throwable != null) {
                log.error(throwable.fillInStackTrace().getMessage()).submit();
            }
            if (Boolean.TRUE.equals(aBoolean)) {
                this.isRefreshing = false;
                this.notifyWindows();
            }
        }));
        if (!future.isDone()) {
            this.notifyWindows();
        }
    }
}
