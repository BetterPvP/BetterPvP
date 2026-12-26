package me.mykindos.betterpvp.clans.world.camp.hall;

import me.mykindos.betterpvp.clans.world.camp.settler.menu.SettlerItems;
import me.mykindos.betterpvp.clans.world.camp.settler.recruit.CampRecruitment;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.menu.Menu;
import me.mykindos.betterpvp.core.menu.Windowed;
import me.mykindos.betterpvp.core.menu.button.BackButton;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import me.mykindos.betterpvp.core.utilities.model.item.ClickActions;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import me.mykindos.betterpvp.core.world.settler.recruit.SettlerCandidate;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import me.mykindos.betterpvp.core.utilities.model.tag.CoinsTag;

/**
 * The Steward's hiring board: settlers looking for work, each for a price. A new set turns up on its own after a
 * while, or at once for a fee.
 */
public class HiringBoardMenu extends AbstractGui implements Windowed {

    private final HallMenus menus;
    private final SiteKey key;
    private final @Nullable Windowed previous;

    HiringBoardMenu(@NotNull HallMenus menus, @NotNull Player viewer, @NotNull SiteKey key,
                    @Nullable Windowed previous) {
        super(9, 3);
        this.menus = menus;
        this.key = key;
        this.previous = previous;
        final CampRecruitment recruitment = menus.getRecruitment();

        final List<SettlerCandidate> board = recruitment.board(key);
        final long refresh = Math.max(0, recruitment.boardRefreshAt(key) - System.currentTimeMillis());
        setItem(4, new SimpleItem(ItemView.builder()
                .material(Material.OAK_SIGN)
                .displayName(Translations.component("clans.camp.hall.hiring.name").color(NamedTextColor.YELLOW)
                        .decorate(TextDecoration.BOLD))
                .lore(Translations.component("clans.camp.hall.hiring.refresh",
                        Component.text(UtilTime.humanReadableFormat(Duration.ofMillis(refresh)))).color(NamedTextColor.GRAY))
                .build()));

        final int first = 13 - Math.min(board.size(), 7) / 2;
        for (int i = 0; i < board.size() && i < 7; i++) {
            final SettlerCandidate candidate = board.get(i);
            final ItemView view = SettlerItems.identity(candidate.getSettler())
                    .material(Material.PLAYER_HEAD)
                    .lore(Translations.component("clans.settler.recruit.price", CoinsTag.of(Component.text(
                            UtilFormat.formatNumber((int) candidate.getPrice()), NamedTextColor.GOLD)))
                            .color(NamedTextColor.GRAY))
                    .action(ClickActions.ALL, Translations.component("clans.camp.hall.settlers.open_card"))
                    .build();
            setItem(first + i, new SimpleItem(view, click -> {
                final Player player = click.getPlayer();
                menus.getCards().openCandidate(player, key, candidate.getSettler().getId(),
                        () -> new HiringBoardMenu(menus, player, key, previous));
            }));
        }

        final Component reroll = CoinsTag.of(Component.text(
                UtilFormat.formatNumber((int) menus.getRecruitConfig().getReroll()), NamedTextColor.GOLD));
        setItem(26, new SimpleItem(ItemView.builder()
                .material(Material.CLOCK)
                .displayName(Translations.component("clans.camp.hall.hiring.reroll", reroll).color(NamedTextColor.YELLOW))
                .action(ClickActions.ALL, Translations.component("clans.camp.hall.hiring.reroll", reroll))
                .build(), click -> recruitment.reroll(click.getPlayer(), key).thenAccept(problem -> {
                    if (problem != null) {
                        menus.refuse(click.getPlayer(), problem, reroll);
                    }
                    new HiringBoardMenu(menus, click.getPlayer(), key, previous).show(click.getPlayer());
                })));
        setItem(22, new BackButton(previous));
        setBackground(Menu.BACKGROUND_ITEM);
    }

    @Override
    public @NotNull Component getTitle() {
        return Translations.component("clans.camp.hall.hiring.name");
    }
}
