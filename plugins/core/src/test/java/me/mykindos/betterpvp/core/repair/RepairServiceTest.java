package me.mykindos.betterpvp.core.repair;

import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.durability.DurabilityComponent;
import me.mykindos.betterpvp.core.item.component.impl.purity.ItemPurity;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.repair.ReinforcementComponent;
import me.mykindos.betterpvp.core.item.component.impl.repair.RepairableComponent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The anvil works out a repair from what lies on it")
class RepairServiceTest {

    // 3 swings, 3x lifetime budget, 10% restored per repair, 3 reinforcements per purity order.
    private final RepairService service = new RepairService(FixedConfig.of(new RepairConfig(3, 3, 0.10, 3)));

    @Test
    @DisplayName("a damaged item with enough reinforcements of its tier is ready, restoring 10% of its durability")
    void aDamagedItemWithEnoughReinforcementsIsReady() {
        final ItemInstance sword = gear(ItemRarity.RARE, 200, 50, null);
        final ItemInstance reinforcements = reinforcement(ItemRarity.RARE, 6);

        final RepairPlan plan = service.resolve(anvil(sword, reinforcements)).orElseThrow();

        assertEquals(RepairPlan.Status.READY, plan.getStatus());
        assertTrue(plan.isCanRepair());
        assertSame(sword, plan.getItem());
        assertEquals(ItemRarity.RARE, plan.getCatalystTier());
        assertEquals(20, plan.getRestoreAmount());
        assertEquals(3, plan.getRequiredSwings());
        assertEquals(6, plan.getRequiredReinforcements());
        assertEquals(List.of(new RepairPlan.ReinforcementConsumption(reinforcements, 6)), plan.getConsumptions());
    }

    @Test
    @DisplayName("an unattuned item is billed as Fragile, two purity orders, like one with no purity")
    void anUnattunedItemIsBilledAsFragile() {
        final ItemInstance sword = gear(ItemRarity.COMMON, 100, 50, new PurityComponent(ItemPurity.PERFECT, false));

        final RepairPlan plan = service.resolve(anvil(sword)).orElseThrow();

        assertEquals(6, plan.getRequiredReinforcements());
        assertEquals(RepairPlan.Status.INSUFFICIENT_CATALYST, plan.getStatus());
    }

    @Test
    @DisplayName("an attuned item's cost grows with its purity: Perfect needs six orders")
    void anAttunedItemsCostGrowsWithPurity() {
        final ItemInstance sword = gear(ItemRarity.COMMON, 100, 50, new PurityComponent(ItemPurity.PERFECT, true));

        final RepairPlan plan = service.resolve(anvil(sword, reinforcement(ItemRarity.COMMON, 18))).orElseThrow();

        assertEquals(18, plan.getRequiredReinforcements());
        assertEquals(RepairPlan.Status.READY, plan.getStatus());
    }

    @Test
    @DisplayName("too few reinforcements show the cost but repair nothing")
    void tooFewReinforcementsShowTheCost() {
        final ItemInstance sword = gear(ItemRarity.RARE, 200, 50, null);

        final RepairPlan plan = service.resolve(anvil(sword, reinforcement(ItemRarity.RARE, 5))).orElseThrow();

        assertEquals(RepairPlan.Status.INSUFFICIENT_CATALYST, plan.getStatus());
        assertFalse(plan.isCanRepair());
        assertEquals(0, plan.getRestoreAmount());
        assertEquals(6, plan.getRequiredReinforcements());
        assertTrue(plan.getConsumptions().isEmpty());
    }

    @Test
    @DisplayName("reinforcements of another tier don't count")
    void reinforcementsOfAnotherTierDontCount() {
        final ItemInstance sword = gear(ItemRarity.RARE, 200, 50, null);

        final RepairPlan plan = service.resolve(anvil(sword, reinforcement(ItemRarity.EPIC, 10))).orElseThrow();

        assertEquals(RepairPlan.Status.INSUFFICIENT_CATALYST, plan.getStatus());
    }

    @Test
    @DisplayName("an item that spent its lifetime budget is exhausted, however much catalyst there is")
    void anItemThatSpentItsBudgetIsExhausted() {
        final ItemInstance sword = gear(ItemRarity.RARE, 100, 50, null);
        sword.getComponent(RepairableComponent.class).orElseThrow().setRestoredLifetime(300);

        final RepairPlan plan = service.resolve(anvil(sword, reinforcement(ItemRarity.RARE, 64))).orElseThrow();

        assertEquals(RepairPlan.Status.EXHAUSTED, plan.getStatus());
        assertFalse(plan.isCanRepair());
        assertTrue(plan.getConsumptions().isEmpty());
    }

    @Test
    @DisplayName("a repair never restores more than the damage or the budget left")
    void aRepairIsClampedToDamageAndBudget() {
        final ItemInstance barelyScratched = gear(ItemRarity.RARE, 200, 5, null);
        assertEquals(5, service.resolve(anvil(barelyScratched, reinforcement(ItemRarity.RARE, 6)))
                .orElseThrow().getRestoreAmount());

        final ItemInstance nearlySpent = gear(ItemRarity.RARE, 200, 100, null);
        nearlySpent.getComponent(RepairableComponent.class).orElseThrow().setRestoredLifetime(593);
        assertEquals(7, service.resolve(anvil(nearlySpent, reinforcement(ItemRarity.RARE, 6)))
                .orElseThrow().getRestoreAmount());
    }

    @Test
    @DisplayName("the cost is taken across stacks in order, leaving the rest")
    void theCostIsTakenAcrossStacks() {
        final ItemInstance sword = gear(ItemRarity.RARE, 200, 50, new PurityComponent(ItemPurity.MODERATE, true));
        final ItemInstance first = reinforcement(ItemRarity.RARE, 4);
        final ItemInstance second = reinforcement(ItemRarity.RARE, 10);

        final RepairPlan plan = service.resolve(anvil(sword, first, second)).orElseThrow();

        assertEquals(9, plan.getRequiredReinforcements());
        assertEquals(List.of(new RepairPlan.ReinforcementConsumption(first, 4),
                new RepairPlan.ReinforcementConsumption(second, 5)), plan.getConsumptions());
    }

    @Test
    @DisplayName("no repair is offered for an undamaged item, two repairable items, or no repairable item")
    void noRepairWithoutExactlyOneDamagedItem() {
        assertEquals(Optional.empty(), service.resolve(anvil(gear(ItemRarity.RARE, 200, 0, null),
                reinforcement(ItemRarity.RARE, 6))));
        assertEquals(Optional.empty(), service.resolve(anvil(gear(ItemRarity.RARE, 200, 50, null),
                gear(ItemRarity.RARE, 200, 50, null), reinforcement(ItemRarity.RARE, 6))));
        assertEquals(Optional.empty(), service.resolve(anvil(reinforcement(ItemRarity.RARE, 6))));
    }

    @Test
    @DisplayName("an empty slot on the anvil is skipped")
    void anEmptySlotIsSkipped() {
        final Map<Integer, ItemInstance> items = anvil(gear(ItemRarity.RARE, 200, 50, null),
                reinforcement(ItemRarity.RARE, 6));
        items.put(7, null);

        assertTrue(service.resolve(items).orElseThrow().isCanRepair());
    }

    private static Map<Integer, ItemInstance> anvil(ItemInstance... items) {
        final Map<Integer, ItemInstance> slots = new HashMap<>();
        for (int i = 0; i < items.length; i++) {
            slots.put(i, items[i]);
        }
        return slots;
    }

    static ItemInstance gear(ItemRarity rarity, int maxDamage, int damage, PurityComponent purity) {
        final DurabilityComponent durability = new DurabilityComponent(maxDamage);
        durability.setDamage(damage);
        final ItemInstance item = item(1);
        when(item.getRarity()).thenReturn(rarity);
        when(item.getComponent(DurabilityComponent.class)).thenReturn(Optional.of(durability));
        when(item.getComponent(RepairableComponent.class)).thenReturn(Optional.of(new RepairableComponent()));
        when(item.getComponent(PurityComponent.class)).thenReturn(Optional.ofNullable(purity));
        return item;
    }

    static ItemInstance reinforcement(ItemRarity tier, int amount) {
        final ItemInstance item = item(amount);
        when(item.getComponent(ReinforcementComponent.class)).thenReturn(Optional.of(new ReinforcementComponent(tier)));
        return item;
    }

    private static ItemInstance item(int amount) {
        final ItemInstance item = mock(ItemInstance.class);
        final ItemStack stack = mock(ItemStack.class);
        when(stack.getAmount()).thenReturn(amount);
        when(item.createItemStack()).thenReturn(stack);
        when(item.getComponent(any())).thenReturn(Optional.empty());
        return item;
    }
}
