package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import me.mykindos.betterpvp.core.world.settler.Settler;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/** Who one settler is: its name, rarity, where it came from, and whether it is a Worker or a Resident. */
class SettlerCardMenu extends AbstractGui implements Windowed {

    private final Settler settler;

    SettlerCardMenu(@NotNull Settler settler, @Nullable Windowed previous) {
        super(9, 3);
        this.settler = settler;

        setItem(12, new SimpleItem(SettlerItems.identity(settler).build()));
        setItem(14, new SimpleItem(SettlerItems.kind(settler)));
        setItem(22, new BackButton(previous));
        setBackground(Menu.BACKGROUND_ITEM);
    }

    @Override
    public @NotNull Component getTitle() {
        return Component.text(settler.getName());
    }
}
