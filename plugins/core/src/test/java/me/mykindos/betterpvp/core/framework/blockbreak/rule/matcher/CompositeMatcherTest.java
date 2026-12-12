package me.mykindos.betterpvp.core.framework.blockbreak.rule.matcher;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Combining block matchers with and, or, xor and not: which blocks each combination matches, and which materials it
 * says it may match, which is what overlap checks between rules rely on.
 */
class CompositeMatcherTest {

    private final MaterialSetMatcher ores = MaterialSetMatcher.of(Material.IRON_ORE, Material.GOLD_ORE);
    private final MaterialSetMatcher iron = MaterialSetMatcher.of(Material.IRON_ORE, Material.IRON_BLOCK);

    @Test
    void andMatchesOnlyWhatEveryChildMatches() {
        final CompositeMatcher both = CompositeMatcher.and(ores, iron);

        assertTrue(both.matches(block(Material.IRON_ORE)));
        assertFalse(both.matches(block(Material.GOLD_ORE)));
        assertEquals(Set.of(Material.IRON_ORE), both.knownMaterials());
    }

    @Test
    void orMatchesWhatAnyChildMatches() {
        final CompositeMatcher either = CompositeMatcher.or(ores, iron);

        assertTrue(either.matches(block(Material.IRON_BLOCK)));
        assertFalse(either.matches(block(Material.STONE)));
        assertEquals(Set.of(Material.IRON_ORE, Material.GOLD_ORE, Material.IRON_BLOCK), either.knownMaterials());
    }

    @Test
    void xorMatchesWhatExactlyOneSideMatches() {
        final CompositeMatcher one = CompositeMatcher.xor(ores, iron);

        assertTrue(one.matches(block(Material.GOLD_ORE)));
        assertTrue(one.matches(block(Material.IRON_BLOCK)));
        assertFalse(one.matches(block(Material.IRON_ORE)));
    }

    @Test
    void notMatchesEverythingElseAndMayMatchAnyOtherMaterial() {
        final CompositeMatcher other = CompositeMatcher.not(ores);

        assertTrue(other.matches(block(Material.STONE)));
        assertFalse(other.matches(block(Material.IRON_ORE)));
        assertTrue(other.knownMaterials().contains(Material.STONE));
        assertFalse(other.knownMaterials().contains(Material.GOLD_ORE));
    }

    @Test
    void matchersOverlapWhenTheyMayMatchACommonMaterial() {
        assertTrue(ores.overlaps(iron));
        assertFalse(ores.overlaps(MaterialSetMatcher.of(Material.DIRT)));
        assertFalse(CompositeMatcher.not(ores).overlaps(MaterialSetMatcher.of(Material.GOLD_ORE)));
    }

    @Test
    void andAndOrNeedAtLeastOneChild() {
        assertThrows(IllegalArgumentException.class, CompositeMatcher::and);
        assertThrows(IllegalArgumentException.class, CompositeMatcher::or);
    }

    @Test
    @Disabled("CLANS-266: EnumSet.copyOf throws on the first child's empty, non-EnumSet material set")
    void anAndWhoseFirstChildKnowsNoMaterialsKnowsNoneEither() {
        final CompositeMatcher nothing = CompositeMatcher.and(MaterialSetMatcher.of(), ores);

        assertEquals(Set.of(), nothing.knownMaterials());
    }

    private static Block block(Material material) {
        final Block block = mock(Block.class);
        when(block.getType()).thenReturn(material);
        return block;
    }
}
