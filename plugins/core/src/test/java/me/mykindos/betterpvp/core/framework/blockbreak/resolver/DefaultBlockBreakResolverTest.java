package me.mykindos.betterpvp.core.framework.blockbreak.resolver;

import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.framework.blockbreak.global.GlobalBlockBreakRules;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakProperties;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakRule;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.RuleLayer;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.matcher.MaterialSetMatcher;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * How a block's break speed is worked out for a player: the vanilla speed as a base, the player's rules layered on
 * top (added, then multiplied, then overridden), and any one of them able to make the block unbreakable.
 */
class DefaultBlockBreakResolverTest {

    // A block vanilla breaks at destroy speed 2 with the right tool, which is 2 x 15 on this scale
    private static final int BASE = 30;

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final GlobalBlockBreakRules globals = mock(GlobalBlockBreakRules.class);
    private final SmartBlockFactory smartBlocks = mock(SmartBlockFactory.class);
    private final Player player = mock(Player.class);
    private final Block block = mock(Block.class);
    private final List<BlockBreakRule> rules = new ArrayList<>();
    private DefaultBlockBreakResolver resolver;

    @BeforeEach
    void setUp() {
        when(smartBlocks.from(block)).thenReturn(Optional.empty());
        when(itemFactory.fromItemStack(any())).thenReturn(Optional.empty());
        when(globals.resolveAll(player, block)).thenReturn(rules);
        when(block.getDestroySpeed(any(ItemStack.class))).thenReturn(2f);
        when(block.isPreferredTool(any(ItemStack.class))).thenReturn(true);
        resolver = new DefaultBlockBreakResolver(itemFactory, globals, smartBlocks);
    }

    @Test
    void withNoRulesABlockBreaksAtItsVanillaSpeed() {
        assertEquals(BASE, speed());
    }

    @Test
    void theWrongToolBreaksAtUnderAThirdOfTheSpeed() {
        when(block.isPreferredTool(any(ItemStack.class))).thenReturn(false);

        assertEquals(Math.round(2f / (100f / 30f) * 15), speed());
    }

    @Test
    void additiveRulesAddUpOnTheBase() {
        rules.add(rule(RuleLayer.ADDITIVE, BlockBreakProperties.breakable(10), 0));
        rules.add(rule(RuleLayer.ADDITIVE, BlockBreakProperties.breakable(5), 0));

        assertEquals(BASE + 15, speed());
    }

    @Test
    void multipliersApplyAfterTheAdditionsAndMultiplyTogether() {
        rules.add(rule(RuleLayer.MULTIPLICATIVE, BlockBreakProperties.multiplier(2.0), 0));
        rules.add(rule(RuleLayer.ADDITIVE, BlockBreakProperties.breakable(10), 0));
        rules.add(rule(RuleLayer.MULTIPLICATIVE, BlockBreakProperties.multiplier(1.5), 0));

        assertEquals((BASE + 10) * 3, speed());
    }

    @Test
    void theHighestPriorityOverrideReplacesEverythingElse() {
        rules.add(rule(RuleLayer.ADDITIVE, BlockBreakProperties.breakable(100), 0));
        rules.add(rule(RuleLayer.OVERRIDE, BlockBreakProperties.breakable(7), 1));
        rules.add(rule(RuleLayer.OVERRIDE, BlockBreakProperties.breakable(9), 5));

        assertEquals(9, speed());
    }

    @Test
    void anyUnbreakableRuleMakesTheBlockUnbreakable() {
        rules.add(rule(RuleLayer.OVERRIDE, BlockBreakProperties.breakable(500), 10));
        rules.add(rule(RuleLayer.ADDITIVE, BlockBreakProperties.unbreakable(), 0));

        assertFalse(resolver.resolve(player, block, new ItemStack(Material.IRON_PICKAXE)).isBreakable());
    }

    @Test
    void aSpeedNeverDropsBelowTheMinimum() {
        when(block.getDestroySpeed(any(ItemStack.class))).thenReturn(0f);
        rules.add(rule(RuleLayer.MULTIPLICATIVE, BlockBreakProperties.multiplier(0.01), 0));

        assertEquals(BlockBreakProperties.MIN_SPEED, speed());
    }

    @Test
    void aHugeSpeedStopsAtTheLargestInteger() {
        rules.add(rule(RuleLayer.MULTIPLICATIVE, BlockBreakProperties.multiplier(1e12), 0));

        assertEquals(Integer.MAX_VALUE, speed());
    }

    @Test
    void anEmptyHandBreaksAtTheVanillaHandSpeed() {
        assertEquals(BASE, resolver.resolve(player, block, null).getBreakSpeed());
    }

    private int speed() {
        return resolver.resolve(player, block, new ItemStack(Material.IRON_PICKAXE)).getBreakSpeed();
    }

    private static BlockBreakRule rule(RuleLayer layer, BlockBreakProperties properties, int priority) {
        // The global rules are stubbed per test, so which blocks a rule names does not matter here
        return BlockBreakRule.of(MaterialSetMatcher.of(Material.STONE), properties, BlockBreakRule.ALWAYS, layer,
                priority);
    }
}
