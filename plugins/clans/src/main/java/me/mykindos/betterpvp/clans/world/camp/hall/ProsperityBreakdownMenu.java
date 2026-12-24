package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.world.camp.settler.prosperity.ProsperityFactors;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Prosperity breakdown's page: the camp's Prosperity, and one entry for each factor with what it adds. */
public class ProsperityBreakdownMenu extends AbstractGui implements Windowed {

    ProsperityBreakdownMenu(@NotNull ProsperityFactors factors, @Nullable Windowed previous) {
        super(9, 4);

        final ItemView.ItemViewBuilder total = ItemView.builder()
                .material(Material.EMERALD)
                .displayName(Translations.component("clans.camp.upgrade.prosperity_breakdown.name")
                        .color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                .lore(Translations.component("clans.camp.prosperity.value",
                        Component.text(factors.getTotal(), NamedTextColor.WHITE)).color(NamedTextColor.GRAY));
        if (factors.getFactors().isEmpty()) {
            total.lore(Translations.component("clans.camp.upgrade.prosperity_breakdown.empty")
                    .color(NamedTextColor.GRAY));
        }
        setItem(4, new SimpleItem(total.build()));

        final List<ProsperityFactors.Factor> shown = factors.getFactors();
        final int first = 22 - Math.min(shown.size(), 7) / 2;
        for (int i = 0; i < shown.size() && i < 7; i++) {
            setItem(first + i, new SimpleItem(factor(shown.get(i))));
        }

        setItem(31, new BackButton(previous));
        setBackground(Menu.BACKGROUND_ITEM);
    }

    private static @NotNull ItemView factor(@NotNull ProsperityFactors.Factor factor) {
        return ItemView.builder()
                .material(Material.PLAYER_HEAD)
                .displayName(Translations.component("clans.camp.upgrade.prosperity_breakdown.settlers",
                        Component.text(factor.getCount()), factor.getRarity().displayName()).color(NamedTextColor.YELLOW))
                .lore(Translations.component("clans.camp.upgrade.prosperity_breakdown.adds", Component.text("+" + factor.getAmount(), NamedTextColor.GREEN))
                        .color(NamedTextColor.GRAY))
                .build();
    }

    @Override
    public @NotNull Component getTitle() {
        return Translations.component("clans.camp.upgrade.prosperity_breakdown.name");
    }
}
