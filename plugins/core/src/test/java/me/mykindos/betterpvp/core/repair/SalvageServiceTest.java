package me.mykindos.betterpvp.core.repair;

import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.repair.ReinforcementComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;
import me.mykindos.betterpvp.core.item.impl.RunicDust;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Salvaging gear turns it into reinforcements of its tier")
class SalvageServiceTest {

    private final ItemRegistry registry = mock(ItemRegistry.class);
    private final RunicDust runicDust = mock(RunicDust.class);
    private final Map<ItemRarity, BaseItem> reinforcements = new EnumMap<>(ItemRarity.class);

    SalvageServiceTest() {
        final Map<NamespacedKey, BaseItem> items = new LinkedHashMap<>();
        for (ItemRarity tier : ItemRarity.values()) {
            final BaseItem reinforcement = mock(BaseItem.class);
            when(reinforcement.getComponent(ReinforcementComponent.class))
                    .thenReturn(Optional.of(new ReinforcementComponent(tier)));
            reinforcements.put(tier, reinforcement);
            items.put(new NamespacedKey("core", tier.name().toLowerCase() + "_reinforcement"), reinforcement);
        }
        final BaseItem plain = mock(BaseItem.class);
        when(plain.getComponent(ReinforcementComponent.class)).thenReturn(Optional.empty());
        items.put(new NamespacedKey("core", "stick"), plain);
        when(registry.getItems()).thenReturn(items);
    }

    @Test
    @DisplayName("a pristine item yields the most, a broken one the least")
    void yieldFollowsRemainingDurability() {
        final SalvageService service = service(0, 0, 0, 0);

        assertEquals(3, salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 0, null)).getYield());
        assertEquals(2, salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 50, null)).getYield());
        assertEquals(1, salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 100, null)).getYield());
    }

    @Test
    @DisplayName("the yield is a reinforcement of the item's own tier when the upgrade roll fails")
    void theYieldMatchesTheItemsTier() {
        final ItemInstance sword = RepairServiceTest.gear(ItemRarity.EPIC, 100, 0, null);

        final SalvagePlan plan = salvage(service(0, 0, 0, 0), sword);

        assertSame(sword, plan.getSource());
        assertSame(reinforcements.get(ItemRarity.EPIC), plan.getReinforcement());
        assertEquals(ItemRarity.EPIC, plan.getTier());
    }

    @Test
    @DisplayName("a won upgrade roll yields the next tier, except at Mythical")
    void anUpgradeRollYieldsTheNextTier() {
        final SalvageService service = service(1, 0, 0, 0);

        final SalvagePlan upgraded = salvage(service, RepairServiceTest.gear(ItemRarity.EPIC, 100, 0, null));
        assertEquals(ItemRarity.LEGENDARY, upgraded.getTier());
        assertSame(reinforcements.get(ItemRarity.LEGENDARY), upgraded.getReinforcement());

        assertEquals(ItemRarity.MYTHICAL,
                salvage(service, RepairServiceTest.gear(ItemRarity.MYTHICAL, 100, 0, null)).getTier());
    }

    @Test
    @DisplayName("an attuned item adds its purity bonus, an unattuned one adds nothing")
    void attunedPurityAddsABonus() {
        final SalvageService service = service(0, 10, 20, 30);

        assertEquals(13, salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 0,
                new PurityComponent(ItemPurity.FRAGILE, true))).getYield());
        assertEquals(23, salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 0,
                new PurityComponent(ItemPurity.POLISHED, true))).getYield());
        assertEquals(33, salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 0,
                new PurityComponent(ItemPurity.PERFECT, true))).getYield());
        assertEquals(3, salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 0,
                new PurityComponent(ItemPurity.PERFECT, false))).getYield());
    }

    @Test
    @DisplayName("stackable items and items that aren't gear can't be salvaged")
    void stackablesAndNonGearCantBeSalvaged() {
        final SalvageService service = service(0, 0, 0, 0);

        assertEquals(Optional.empty(), service.resolve(RepairServiceTest.gear(ItemRarity.RARE, 100, 0, null), held(64)));
        assertEquals(Optional.empty(), service.resolve(RepairServiceTest.reinforcement(ItemRarity.RARE, 1), held(1)));
    }

    @Test
    @DisplayName("a tier with no registered reinforcement can't be salvaged")
    void aTierWithoutReinforcementCantBeSalvaged() {
        when(registry.getItems()).thenReturn(Map.of());

        assertEquals(Optional.empty(), service(0, 0, 0, 0)
                .resolve(RepairServiceTest.gear(ItemRarity.RARE, 100, 0, null), held(1)));
    }

    @Test
    @DisplayName("the reinforcement lookup is built once, on first use")
    void theLookupIsBuiltOnce() {
        final SalvageService service = service(0, 0, 0, 0);

        salvage(service, RepairServiceTest.gear(ItemRarity.RARE, 100, 0, null));
        salvage(service, RepairServiceTest.gear(ItemRarity.EPIC, 100, 0, null));

        verify(registry, times(1)).getItems();
    }

    @Test
    @DisplayName("a rune of any rarity turns into runic dust in that rarity's range")
    void aRuneTurnsIntoRunicDust() {
        final SalvageService service = service(0, 0, 0, 0);
        final Map<ItemRarity, int[]> ranges = Map.of(
                ItemRarity.COMMON, new int[]{1, 2},
                ItemRarity.UNCOMMON, new int[]{3, 4},
                ItemRarity.RARE, new int[]{4, 5},
                ItemRarity.EPIC, new int[]{5, 6},
                ItemRarity.LEGENDARY, new int[]{10, 15},
                ItemRarity.MYTHICAL, new int[]{20, 25});

        ranges.forEach((rarity, range) -> {
            final ItemInstance rune = mock(ItemInstance.class);
            when(rune.getBaseItem()).thenReturn(mock(RuneItem.class));
            when(rune.getRarity()).thenReturn(rarity);

            for (int i = 0; i < 20; i++) {
                final SalvagePlan plan = service.resolve(rune, held(16)).orElseThrow();
                assertSame(runicDust, plan.getReinforcement());
                assertEquals(rarity, plan.getTier());
                assertTrue(plan.getYield() >= range[0] && plan.getYield() <= range[1],
                        rarity + " yielded " + plan.getYield());
            }
        });
    }

    private SalvageService service(double upgradeChance, int low, int mid, int high) {
        return new SalvageService(registry, runicDust,
                FixedConfig.of(new SalvageConfig(upgradeChance, 1, 3, low, mid, high)));
    }

    private static SalvagePlan salvage(SalvageService service, ItemInstance item) {
        when(item.getBaseItem()).thenReturn(mock(BaseItem.class));
        return service.resolve(item, held(1)).orElseThrow();
    }

    private static ItemStack held(int maxStackSize) {
        final ItemStack stack = mock(ItemStack.class);
        when(stack.getMaxStackSize()).thenReturn(maxStackSize);
        when(stack.getAmount()).thenReturn(1);
        return stack;
    }
}
