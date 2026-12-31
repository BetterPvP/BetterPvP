package me.mykindos.betterpvp.core.inventory.item.impl.controlitem;

import me.mykindos.betterpvp.core.inventory.gui.AbstractScrollGui;
import me.mykindos.betterpvp.core.inventory.gui.ScrollGui;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;

/**
 * Scrolls in a {@link AbstractScrollGui}
 */
public abstract class ScrollItem extends ControlItem<ScrollGui<?>> {
    
    private final HashMap<ClickType, Integer> scroll;
    
    public ScrollItem(int scrollLeftClick) {
        scroll = new HashMap<>();
        scroll.put(ClickType.LEFT, scrollLeftClick);
        scroll.put(ClickType.SHIFT_LEFT, scrollLeftClick * 5);
    }
    
    public ScrollItem(HashMap<ClickType, Integer> scroll) {
        this.scroll = scroll;
    }
    
    @Override
    public void handleClick(@NotNull ClickType clickType, @NotNull Player player, @NotNull InventoryClickEvent event) {
        if (scroll.containsKey(clickType)) {
            final int line = getGui().getCurrentLine();
            getGui().scroll(scroll.get(clickType));
            if (line != getGui().getCurrentLine()) SoundEffect.MENU_CLICK.play(player);
        }
    }
    
}
