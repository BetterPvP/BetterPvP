package me.mykindos.betterpvp.core.framework.blockbreak.component;

import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakProperties;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakRule;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockMatcher;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.matcher.MaterialSetMatcher;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.preset.BlockGroup;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A tool's break rules: one rule per material at most, the matching one chosen for a block, copies kept apart, and
 * one lore line per named block group, or a single one with the tool's fastest speed.
 */
class ToolComponentTest {

    private final BlockBreakRule ores = rule(MaterialSetMatcher.of(Material.IRON_ORE, Material.GOLD_ORE), 90);
    private final BlockBreakRule stone = rule(MaterialSetMatcher.of(Material.STONE), 60);

    @Test
    void theRuleForTheBlockIsChosen() {
        final ToolComponent tool = new ToolComponent().addRule(ores).addRule(stone);

        assertEquals(Optional.of(stone), tool.resolve(block(Material.STONE)));
        assertEquals(Optional.of(ores), tool.resolve(block(Material.GOLD_ORE)));
        assertEquals(Optional.empty(), tool.resolve(block(Material.DIRT)));
    }

    @Test
    void twoRulesMayNotCoverTheSameMaterial() {
        final ToolComponent tool = new ToolComponent().addRule(ores);

        assertThrows(IllegalArgumentException.class,
                () -> tool.addRule(rule(MaterialSetMatcher.of(Material.GOLD_ORE, Material.COAL_ORE), 30)));
        assertEquals(List.of(ores), tool.getRules());
    }

    @Test
    void aCopyKeepsTheRulesButChangesApart() {
        final ToolComponent tool = new ToolComponent().addRule(ores);

        final ToolComponent copy = tool.copy();
        copy.addRule(stone);

        assertEquals(List.of(ores), tool.getRules());
        assertEquals(List.of(ores, stone), copy.getRules());
    }

    @Test
    void theRulesHandedOutCannotBeChanged() {
        final ToolComponent tool = new ToolComponent().addRule(ores);

        assertThrows(UnsupportedOperationException.class, () -> tool.getRules().add(stone));
    }

    @Test
    void eachNamedBlockGroupGetsItsOwnLoreLine() {
        final ToolComponent tool = new ToolComponent()
                .addRule(rule(new BlockGroup("ores", MaterialSetMatcher.of(Material.IRON_ORE)), 90))
                .addRule(rule(new BlockGroup("rock", MaterialSetMatcher.of(Material.STONE)), 60));

        assertEquals(2, tool.getLines(mock(ItemInstance.class)).size());
    }

    @Test
    void unnamedRulesShareOneLoreLine() {
        final ToolComponent tool = new ToolComponent().addRule(ores).addRule(stone);

        assertEquals(1, tool.getLines(mock(ItemInstance.class)).size());
    }

    @Test
    void aToolWithoutRulesHasNoLore() {
        assertTrue(new ToolComponent().getLines(mock(ItemInstance.class)).isEmpty());
    }

    private static BlockBreakRule rule(BlockMatcher matcher, int speed) {
        return BlockBreakRule.of(matcher, BlockBreakProperties.breakable(speed));
    }

    private static Block block(Material material) {
        final Block block = mock(Block.class);
        when(block.getType()).thenReturn(material);
        return block;
    }
}
