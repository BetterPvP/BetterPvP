package me.mykindos.betterpvp.core.framework.blockbreak.global;

import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakProperties;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.BlockBreakRule;
import me.mykindos.betterpvp.core.framework.blockbreak.rule.matcher.MaterialSetMatcher;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The per-player block break rules: each player's own, matched by block and by a condition on the player, and gone
 * once they leave.
 */
class GlobalBlockBreakRulesImplTest {

    private final GlobalBlockBreakRulesImpl rules = new GlobalBlockBreakRulesImpl();
    private final Block stone = block(Material.STONE);
    private final Block dirt = block(Material.DIRT);
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aRuleAppliesOnlyToItsPlayerAndItsBlocks() {
        final BlockBreakRule stoneOnly = onStone();
        rules.addRule(player.getUniqueId(), stoneOnly);

        assertEquals(List.of(stoneOnly), rules.resolveAll(player, stone));
        assertEquals(List.of(), rules.resolveAll(player, dirt));
        assertEquals(List.of(), rules.resolveAll(server.addPlayer(), stone));
    }

    @Test
    void aRuleWhoseConditionFailsDoesNotApply() {
        rules.addRule(player.getUniqueId(), BlockBreakRule.of(MaterialSetMatcher.of(Material.STONE),
                BlockBreakProperties.breakable(5), p -> false));

        assertEquals(Optional.empty(), rules.resolve(player, stone));
    }

    @Test
    void theFirstMatchingRuleIsTheOneResolved() {
        final BlockBreakRule first = onStone();
        final BlockBreakRule second = onStone();
        rules.addRule(player.getUniqueId(), first);
        rules.addRule(player.getUniqueId(), second);

        assertEquals(Optional.of(first), rules.resolve(player, stone));
        assertEquals(List.of(first, second), rules.resolveAll(player, stone));
    }

    @Test
    void removingTheLastRuleLeavesThePlayerWithNone() {
        final BlockBreakRule rule = onStone();
        rules.addRule(player.getUniqueId(), rule);

        rules.removeRule(player.getUniqueId(), rule);

        assertEquals(List.of(), rules.getRules(player.getUniqueId()));
        assertEquals(Optional.empty(), rules.resolve(player, stone));
    }

    @Test
    void theRulesHandedOutCannotBeChangedFromOutside() {
        rules.addRule(player.getUniqueId(), onStone());

        final List<BlockBreakRule> handedOut = rules.getRules(player.getUniqueId());

        assertThrows(UnsupportedOperationException.class, () -> handedOut.add(onStone()));
    }

    @Test
    void leavingTheServerClearsAPlayersRules() {
        rules.addRule(player.getUniqueId(), onStone());

        rules.onQuit(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));

        assertTrue(rules.getRules(player.getUniqueId()).isEmpty());
    }

    private static BlockBreakRule onStone() {
        return BlockBreakRule.of(MaterialSetMatcher.of(Material.STONE), BlockBreakProperties.breakable(5));
    }

    private static Block block(Material material) {
        final Block block = mock(Block.class);
        when(block.getType()).thenReturn(material);
        return block;
    }
}
