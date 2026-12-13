package me.mykindos.betterpvp.core.menu.quick;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.item.menu.viewer.GuiItemViewer;
import me.mykindos.betterpvp.core.item.menu.viewer.RecipeBrowsing;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.recipe.crafting.menu.CraftingTableMenus;
import me.mykindos.betterpvp.core.recipe.crafting.menu.GuiCraftingTable;
import me.mykindos.betterpvp.core.settings.menus.SettingsMenu;
import me.mykindos.betterpvp.core.stats.menu.LeaderboardCategoryMenu;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

@Singleton
public class QuickMenu {

    private final Core core;
    private final CraftingTableMenus craftingTableMenus;
    private final RecipeBrowsing recipeBrowsing;
    private final LeaderboardManager leaderboardManager;

    @Inject
    QuickMenu(Core core, CraftingTableMenus craftingTableMenus, RecipeBrowsing recipeBrowsing,
              LeaderboardManager leaderboardManager) {
        this.core = core;
        this.craftingTableMenus = craftingTableMenus;
        this.recipeBrowsing = recipeBrowsing;
        this.leaderboardManager = leaderboardManager;
    }

    public static boolean shouldDisplay(Player player) {
        final GameMode mode = player.getGameMode();
        return mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
    }

    public static boolean isQuickMenuButton(ItemStack itemStack) {
        if (itemStack == null) return false;
        for (int i = 0; i < 4; i++) {
            ItemProvider button = getQuickMenuButton(i);
            if (button != null && button.get().equals(itemStack)) {
                return true;
            }
        }
        return false;
    }

    public static ItemProvider getQuickMenuButton(int button) {
        return switch (button) {
            case 1 -> settingsButton();
            case 2 -> craftingButton();
            case 3 -> itemsButton();
            case 4 -> leaderboardButton();
            default -> null;
        };
    }

    public boolean useQuickMenuButton(Client client, Player player, int button) {
        return switch (button) {
            case 1 -> {
                UtilServer.runTask(core, () -> {
                    swapCursor(player, () -> new SettingsMenu(player, client).show(player));
                });
                yield true;
            }
            case 2 -> {
                UtilServer.runTask(core, () -> {
                    swapCursor(player, () -> {
                        final GuiCraftingTable gui = craftingTableMenus.create();
                        gui.show(player);
                    });
                });
                yield true;
            }
            case 3 -> {
                UtilServer.runTask(core, () -> {
                    swapCursor(player, () -> {
                        new GuiItemViewer(recipeBrowsing).show(player);
                    });
                });
                yield true;
            }
            case 4 -> {
                UtilServer.runTask(core, () -> {
                    swapCursor(player, () -> {
                        new LeaderboardCategoryMenu(leaderboardManager).show(player);
                    });
                });
                yield true;
            }
            default -> false;
        };
    }

    private void swapCursor(Player player, Runnable runnable) {
        final ItemStack cursor = player.getItemOnCursor();
        player.setItemOnCursor(null);
        runnable.run();
        UtilServer.runTask(core, () -> player.setItemOnCursor(cursor));
    }

    private static ItemProvider craftingButton() {
        return ItemView.builder()
                .material(Material.PAPER)
                .itemModel(Key.key("betterpvp", "menu/icon/regular/crafting_table_icon"))
                .displayName(Translations.component("core.menu.quick.button.crafting.name").color(TextColor.color(255, 149, 28)).decorate(TextDecoration.BOLD))
                .build();
    }

    private static ItemProvider settingsButton() {
        return ItemView.builder()
                .material(Material.PAPER)
                .itemModel(Key.key("betterpvp", "menu/icon/regular/settings_icon"))
                .displayName(Translations.component("core.menu.quick.button.settings.name").color(TextColor.color(209, 209, 209)).decorate(TextDecoration.BOLD))
                .lore(Translations.component("core.menu.quick.button.settings.lore").color(NamedTextColor.GRAY)
                        .appendSpace()
                        .append(Component.text("/settings", NamedTextColor.WHITE)))
                .build();
    }

    private static ItemProvider itemsButton() {
        return ItemView.builder()
                .material(Material.PAPER)
                .itemModel(Key.key("betterpvp", "menu/icon/regular/chest_icon"))
                .displayName(Translations.component("core.menu.quick.button.items.name").color(TextColor.color(255, 205, 66)).decorate(TextDecoration.BOLD))
                .lore(Translations.component("core.menu.quick.button.items.lore").color(NamedTextColor.GRAY)
                        .appendSpace()
                        .append(Component.text("/items", NamedTextColor.YELLOW)))
                .build();
    }

    private static ItemProvider leaderboardButton() {
        return ItemView.builder()
                .material(Material.PAPER)
                .itemModel(Key.key("betterpvp", "menu/icon/regular/rank_icon"))
                .displayName(Translations.component("core.menu.quick.button.leaderboards.name").color(TextColor.color(158, 255, 66)).decorate(TextDecoration.BOLD))
                .lore(Translations.component("core.menu.quick.button.leaderboards.lore").color(NamedTextColor.GRAY)
                        .appendSpace()
                        .append(Component.text("/top", NamedTextColor.GREEN)))
                .build();
    }

}
