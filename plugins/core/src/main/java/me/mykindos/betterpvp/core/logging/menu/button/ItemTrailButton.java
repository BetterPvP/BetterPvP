package me.mykindos.betterpvp.core.logging.menu.button;

import lombok.Setter;
import me.mykindos.betterpvp.core.inventory.item.impl.AbstractItem;
import me.mykindos.betterpvp.core.logging.item.ItemEventRepository;
import me.mykindos.betterpvp.core.logging.menu.ItemTrailMenu;
import me.mykindos.betterpvp.core.menu.PreviousableButton;
import me.mykindos.betterpvp.core.menu.Windowed;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Opens the item trail of whatever {@code key} is {@code value}: an item's whole trail, or a player's steps.
 */
public abstract class ItemTrailButton extends AbstractItem implements PreviousableButton {
    protected final String name;
    private final String key;
    private final String value;
    private final ItemEventRepository itemEvents;
    @Setter
    private Windowed previous;

    protected ItemTrailButton(String name, String key, String value, ItemEventRepository itemEvents,
                              Windowed previous) {
        this.name = name;
        this.key = key;
        this.value = value;
        this.itemEvents = itemEvents;
        this.previous = previous;
    }

    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent event) {
        new ItemTrailMenu(name, key, value, itemEvents, previous).show(player);

    }
}
