package me.mykindos.betterpvp.core.vote.menu;

import me.mykindos.betterpvp.core.Core;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.loot.Loot;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.LootTableRegistry;
import me.mykindos.betterpvp.core.loot.item.GivenItemLoot;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The voting crate")
class VotingCrateMenuTest {

    /** The reel's nine items plus the 44 it rolls in, as the menu does before it stops. */
    private static final int ROLLS = 44;
    private static final NamespacedKey LEGENDARY = new NamespacedKey("core", "legendary");

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ItemRegistry itemRegistry = mock(ItemRegistry.class);
    private final LootTableRegistry lootTables = mock(LootTableRegistry.class);
    private final BaseItem legendary = mock(BaseItem.class);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkitGaps.fillDefaultAttributeModifiers();
        final GivenItemLoot loot = mock(GivenItemLoot.class);
        when(loot.getItemKey()).thenReturn(LEGENDARY);
        when(loot.getMinAmount()).thenReturn(1);
        when(loot.getMaxAmount()).thenReturn(1);
        final ItemView icon = mock(ItemView.class);
        when(icon.get()).thenAnswer(call -> new ItemStack(Material.DIAMOND_SWORD));
        when(loot.getIcon()).thenReturn(icon);

        final LootTable table = mock(LootTable.class);
        final Multimap<Integer, Loot<?, ?>> weighted = ArrayListMultimap.create();
        weighted.put(1, loot);
        when(table.getWeightedLoot()).thenReturn(weighted);
        when(table.getChances()).thenReturn(Map.of(loot, 1f));
        when(lootTables.loadLootTable("voting_crate")).thenReturn(table);

        when(itemRegistry.getItem(LEGENDARY)).thenReturn(legendary);
        when(itemFactory.create(legendary)).thenAnswer(call -> {
            final ItemInstance instance = mock(ItemInstance.class);
            when(instance.createItemStack()).thenReturn(new ItemStack(Material.NETHERITE_SWORD));
            return instance;
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("makes only the item won, so a spin gives out one item id")
    void makesOnlyTheItemWon() {
        final VotingCrateMenu menu = new VotingCrateMenu(mock(Core.class), itemFactory, itemRegistry, lootTables);
        for (int roll = 0; roll < ROLLS; roll++) {
            menu.roll();
        }
        verify(itemFactory, never()).create(any());

        final ItemStack won = menu.claim(4);

        verify(itemFactory, times(1)).create(legendary);
        assertEquals(Material.NETHERITE_SWORD, won.getType(), "the item handed over is the one made for real");
    }
}
