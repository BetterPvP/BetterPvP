package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.Settler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;


/** The items that show who a settler is, shared by its card and by a candidate's. */
public final class SettlerItems {

    private SettlerItems() {
    }

    /** Name in its rarity's colour, its rarity tag, and where it came from. */
    public static @NotNull ItemView.ItemViewBuilder identity(@NotNull Settler settler) {
        final ItemView.ItemViewBuilder view = ItemView.builder()
                .material(Material.NAME_TAG)
                .displayName(Component.text(settler.getName(), settler.getRarity().getColor()))
                .lore(SettlerTags.rarity(settler.getRarity()));
        if (settler.getHistory() != null) {
            final ComponentLike[] args = settler.getHistoryArgs().stream()
                    .map(Component::text)
                    .toArray(ComponentLike[]::new);
            view.lore(Translations.component(settler.getHistory(), args).color(NamedTextColor.GRAY));
        }
        return view;
    }

    /** Whether it builds or wanders. */
    static @NotNull ItemView kind(@NotNull Settler settler) {
        return ItemView.builder()
                .material(settler.isWorker() ? Material.IRON_PICKAXE : Material.LEATHER_BOOTS)
                .hideAdditionalTooltip(true)
                .displayName(settler.getKind().displayName().color(NamedTextColor.YELLOW))
                .lore(Translations.component(settler.isWorker()
                        ? "clans.settler.card.builds" : "clans.settler.card.wanders").color(NamedTextColor.GRAY))
                .build();
    }
}
