package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import me.mykindos.betterpvp.core.utilities.model.item.ClickActions;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerTags;

/**
 * Everyone living in the camp, with how many more it has room for and for how many Workers. Filters
 * narrow it by kind and by what they are doing, and clicking a settler opens its card.
 */
public class SettlerRosterMenu extends AbstractGui implements Windowed {

    private static final int FIRST_SLOT = 9;
    private static final int SLOTS = 36;
    /** Kind filters in the order a click cycles through them. Null shows everyone. */
    private static final List<SettlerKind> KINDS = Arrays.asList(null, SettlerKind.WORKER, SettlerKind.RESIDENT);
    private static final List<SettlerState> STATES = Arrays.asList(null, SettlerState.WORKING, SettlerState.IDLE);

    private final HallMenus menus;
    private final SiteKey key;
    private final @Nullable Windowed previous;
    private final int kind;
    private final int state;

    SettlerRosterMenu(@NotNull HallMenus menus, @NotNull SiteKey key, @Nullable Windowed previous, int kind,
                      int state) {
        super(9, 6);
        this.menus = menus;
        this.key = key;
        this.previous = previous;
        this.kind = kind;
        this.state = state;

        final Roster roster = menus.getSettlers().roster(key).orElseGet(Roster::new);
        setItem(4, summary(roster));
        setItem(1, kindFilter());
        setItem(7, stateFilter());

        final List<Settler> shown = roster.getSettlers().stream().filter(this::shows).toList();
        for (int i = 0; i < shown.size() && i < SLOTS; i++) {
            final Settler settler = shown.get(i);
            setItem(FIRST_SLOT + i, new SimpleItem(entry(settler), click ->
                    menus.getCards().open(click.getPlayer(), key, settler.getId(), this)));
        }
        setItem(49, new BackButton(previous));
        setBackground(Menu.BACKGROUND_ITEM);
    }

    private boolean shows(@NotNull Settler settler) {
        final SettlerKind wanted = KINDS.get(kind);
        final SettlerState wantedState = STATES.get(state);
        return (wanted == null || settler.getKind() == wanted) && (wantedState == null || settler.getState() == wantedState);
    }

    private @NotNull SimpleItem summary(@NotNull Roster roster) {
        return new SimpleItem(ItemView.builder()
                .material(Material.BELL)
                .displayName(Translations.component("clans.camp.hall.settlers.population",
                        Component.text(roster.size()), Component.text(menus.getSettlers().populationCap(key)))
                        .color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD))
                .lore(Translations.component("clans.camp.hall.settlers.workers",
                        Component.text(roster.workers(), NamedTextColor.WHITE),
                        Component.text(menus.getSettlers().workerCap(key), NamedTextColor.WHITE)).color(NamedTextColor.GRAY))
                .lore(Translations.component("clans.camp.prosperity.value",
                        Component.text(menus.getProsperity().of(key), NamedTextColor.WHITE)).color(NamedTextColor.GRAY))
                .build());
    }

    private @NotNull SimpleItem kindFilter() {
        final SettlerKind wanted = KINDS.get(kind);
        final Component shown = wanted == null ? Translations.component("clans.camp.hall.settlers.everyone")
                : wanted.displayName();
        return filter(Material.IRON_PICKAXE, "clans.camp.hall.settlers.filter_kind", shown,
                player -> new SettlerRosterMenu(menus, key, previous, (kind + 1) % KINDS.size(), state)
                        .show(player));
    }

    private @NotNull SimpleItem stateFilter() {
        final SettlerState wanted = STATES.get(state);
        final Component shown = wanted == null ? Translations.component("clans.camp.hall.settlers.everyone")
                : Translations.component("clans.settler.card.state." + wanted.name().toLowerCase(Locale.ROOT));
        return filter(Material.CLOCK, "clans.camp.hall.settlers.filter_state", shown,
                player -> new SettlerRosterMenu(menus, key, previous, kind, (state + 1) % STATES.size())
                        .show(player));
    }

    private static @NotNull SimpleItem filter(@NotNull Material icon, @NotNull String name, @NotNull Component shown,
                                              @NotNull Consumer<Player> next) {
        return new SimpleItem(ItemView.builder()
                .material(icon)
                .hideAdditionalTooltip(true)
                .displayName(Translations.component(name, shown.color(NamedTextColor.WHITE)).color(NamedTextColor.YELLOW))
                .action(ClickActions.ALL, Translations.component("clans.camp.hall.settlers.next_filter"))
                .build(), click -> next.accept(click.getPlayer()));
    }

    private @NotNull ItemView entry(@NotNull Settler settler) {
        return ItemView.builder()
                .material(Material.PLAYER_HEAD)
                .displayName(Component.text(settler.getName(), settler.getRarity().getColor()))
                .lore(SettlerTags.rarity(settler.getRarity()))
                .lore(settler.getKind().displayName().color(NamedTextColor.YELLOW))
                .lore(Translations.component("clans.settler.card.state." + settler.getState().name().toLowerCase(Locale.ROOT))
                        .color(NamedTextColor.GRAY))
                .action(ClickActions.ALL, Translations.component("clans.camp.hall.settlers.open_card"))
                .build();
    }

    @Override
    public @NotNull Component getTitle() {
        return Translations.component("clans.camp.hall.settlers.name");
    }
}
