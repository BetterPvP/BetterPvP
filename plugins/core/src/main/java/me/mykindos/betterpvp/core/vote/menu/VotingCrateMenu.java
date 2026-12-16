package me.mykindos.betterpvp.core.vote.menu;

import io.papermc.paper.datacomponent.DataComponentTypes;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.gui.SlotElement;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.inventory.item.ItemWrapper;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.inventory.window.Window;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.loot.Loot;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.loot.economy.CoinLoot;
import me.mykindos.betterpvp.core.loot.item.ItemLoot;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

public class VotingCrateMenu extends AbstractGui {

    private static final int ROWS = 3;
    private static final int COLUMNS = 9;
    private static final int MIDDLE_ROW_START = 9;

    /**
     * One item on the reel. Its display item is the loot's preview icon. A custom item is only made for real if it is
     * won, so the items that scroll past get no id; {@code rewardItem} is handed over as it is for everything else.
     */
    private record RollItem(ItemStack displayItem, ItemStack rewardItem, @Nullable BaseItem baseItem) {}

    private final LootTable lootTable;
    private final List<RollItem> rollItems = new ArrayList<>();
    private final Random random = new Random();
    private final Core plugin;
    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;


    public VotingCrateMenu(Core plugin, ItemFactory itemFactory, ItemRegistry itemRegistry, LootTableRegistry lootTableRegistry) {
        super(COLUMNS, ROWS);
        this.plugin = plugin;
        this.itemRegistry = itemRegistry;
        this.lootTable = lootTableRegistry.loadLootTable("voting_crate");
        this.itemFactory = itemFactory;

        // Fill borders
        ItemProvider border = new ItemWrapper(ItemView.builder().material(Material.GRAY_STAINED_GLASS_PANE).displayName(Component.text(" ")).build().toItemStack());
        for (int i = 0; i < 9; i++) {
            setSlotElement(i, new SlotElement.ItemSlotElement(new SimpleItem(border)));
            setSlotElement(i + 18, new SlotElement.ItemSlotElement(new SimpleItem(border)));
        }

        // Target indicators
        ItemProvider target = new ItemWrapper(ItemView.builder().material(Material.HOPPER).displayName(Translations.component("core.menu.vote.button.winning-slot.name").color(NamedTextColor.YELLOW)).build().toItemStack());
        setSlotElement(4, new SlotElement.ItemSlotElement(new SimpleItem(target)));
        setSlotElement(22, new SlotElement.ItemSlotElement(new SimpleItem(target)));

        // Pre-fill roll items
        if (!lootTable.getWeightedLoot().isEmpty()) {
            for (int i = 0; i < 9; i++) {
                rollItems.add(createRollItem(getRandomWeightedLoot()));
            }
        }
    }

    private RollItem createRollItem(Loot<?, ?> loot) {
        ItemStack displayItem = loot.getIcon().get();
        ItemStack rewardItem = displayItem.clone();
        BaseItem baseItem = null;
        if (loot instanceof ItemLoot<?> itemLoot) {
            baseItem = itemRegistry.getItem(itemLoot.getItemKey());
            int amount = itemLoot.getMinAmount();
            if (itemLoot.getMaxAmount() > itemLoot.getMinAmount()) {
                amount = random.nextInt(itemLoot.getMaxAmount() - itemLoot.getMinAmount() + 1) + itemLoot.getMinAmount();
            }
            displayItem.setAmount(amount);
            rewardItem.setAmount(amount);
        } else if (loot instanceof CoinLoot<?> coinLoot) {
            int amount = coinLoot.getMinAmount();
            if (coinLoot.getMaxAmount() > coinLoot.getMinAmount()) {
                amount = random.nextInt(coinLoot.getMaxAmount() - coinLoot.getMinAmount() + 1) + coinLoot.getMinAmount();
            }
            ItemStack coinItem = coinLoot.getCoinType().generateItem(amount);
            displayItem = coinItem;
            rewardItem = coinItem.clone();
        }
        return new RollItem(displayItem, rewardItem, baseItem);
    }

    /**
     * Makes the item that was won. A custom item is made here, once, so it is the only one the spin gives an id to.
     */
    ItemStack claim(int slot) {
        final RollItem roll = rollItems.get(slot);
        if (roll.baseItem() == null) {
            return roll.rewardItem();
        }
        final ItemStack reward = itemFactory.create(roll.baseItem()).createItemStack();
        reward.setAmount(roll.rewardItem().getAmount());
        return reward;
    }

    private Loot<?, ?> getRandomWeightedLoot() {
        Map<Loot<?, ?>, Float> chances = lootTable.getChances();
        float totalWeight = 0;
        for (float chance : chances.values()) {
            totalWeight += chance;
        }

        float r = random.nextFloat() * totalWeight;
        float cumulative = 0;
        for (Map.Entry<Loot<?, ?>, Float> entry : chances.entrySet()) {
            cumulative += entry.getValue();
            if (r <= cumulative) {
                return entry.getKey();
            }
        }

        return chances.keySet().iterator().next();
    }

    public void show(Player player) {
        if (lootTable.getWeightedLoot().isEmpty()) {
            UtilMessage.message(player, "core.prefix.voting", Translations.component("core.vote.empty").color(NamedTextColor.RED));
            return;
        }

        Window.single()
                .setGui(this)
                .setTitle(Translations.component("core.menu.vote.title").color(NamedTextColor.DARK_AQUA))
                .open(player);

        startRolling(player);
    }

    private void startRolling(Player player) {
        new BukkitRunnable() {
            int ticks = 0;
            int delay = 1;
            int count = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }

                if (count > 20) delay = 2;
                if (count > 28) delay = 3;
                if (count > 33) delay = 5;
                if (count > 38) delay = 10;

                if (ticks % delay == 0) {
                    roll();
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1, 1);
                    count++;
                }

                ticks++;

                if (count > 43) {
                    ItemStack winner = claim(4); // Winning slot is at index 4 (middle of 9)
                    if (winner != null) {
                        Component name;
                        if (winner.getItemMeta().hasDisplayName()) {
                            name = Objects.requireNonNull(winner.getItemMeta().displayName());
                        } else {
                            name = Objects.requireNonNullElse(winner.getData(DataComponentTypes.ITEM_NAME),
                                    Component.translatable(winner.getType().translationKey()));
                        }
                        Component winText = Component.text("You won: ", NamedTextColor.YELLOW)
                                .append(name.hoverEvent(Translations.renderItemStack(winner, player.locale())))
                                .append(Component.text("!", NamedTextColor.YELLOW));
                        UtilMessage.message(player, "core.prefix.voting", winText);
                        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1);
                        UtilItem.insert(player, winner);
                    }
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    void roll() {
        if (lootTable.getWeightedLoot().isEmpty()) return;

        for (int i = 0; i < 8; i++) {
            rollItems.set(i, rollItems.get(i + 1));
        }

        rollItems.set(8, createRollItem(getRandomWeightedLoot()));

        for (int i = 0; i < 9; i++) {
            ItemStack item = rollItems.get(i).displayItem();
            setSlotElement(MIDDLE_ROW_START + i, new SlotElement.ItemSlotElement(new SimpleItem(new ItemWrapper(item))));
        }
    }
}
