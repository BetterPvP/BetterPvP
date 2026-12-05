package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An augment whose behaviour isn't in the game (a behaviour override with no {@link SkillOverride} bound) is
 * unobtainable: rerolls never give it and the Imbuement Pedestal refuses it. Binding an override un-gates it.
 */
@DisplayName("Gating unimplemented behaviour overrides")
class AugmentGatingTest {

    private static final AugmentItemTypes NO_ITEMS = new AugmentItemTypes() {
        @Override
        public @Nullable SkillType weaponType(@NotNull Item item) {
            return null;
        }

        @Override
        public boolean isArmor(@NotNull Item item) {
            return false;
        }

        @Override
        public @Nullable Role armorRole(@NotNull Item item) {
            return null;
        }
    };

    private final Map<String, SkillAugment> catalogue = new LinkedHashMap<>();
    private Predicate<SkillAugment> implemented;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        SkillAugments.launch().forEach(augment -> catalogue.put(augment.getId(), augment));
        // Only Shadowstep and Multishot have a behaviour bound here
        implemented = SkillAugmentRegistry.implementedBy(() -> Set.of(
                SkillOverride.of(SkillAugments.SHADOWSTEP, skill -> true, (base, tier) -> null),
                SkillOverride.of(SkillAugments.MULTISHOT, skill -> true, (base, tier) -> null)));
        catalogue.values().forEach(augment -> augment.setImplemented(implemented.test(augment)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("level and stat augments are always implemented; an override only when one is bound for its id")
    void implementedFromTheBoundSet() {
        assertTrue(implemented.test(catalogue.get("sword-mastery")));
        assertTrue(implemented.test(catalogue.get("swiftness")));
        assertTrue(implemented.test(catalogue.get("shadowstep")));
        assertTrue(implemented.test(catalogue.get("multishot")));
        assertFalse(implemented.test(catalogue.get("cluster-bomb")));
        assertFalse(implemented.test(catalogue.get("pierce")));

        final Predicate<SkillAugment> bound = SkillAugmentRegistry.implementedBy(() -> Set.of(
                SkillOverride.of(SkillAugments.CLUSTER_BOMB, skill -> true, (base, tier) -> null)));
        assertTrue(bound.test(catalogue.get("cluster-bomb")), "binding an override un-gates its augment");
    }

    @Test
    @DisplayName("an unimplemented augment is not obtainable, even while enabled")
    void notObtainable() {
        assertTrue(catalogue.get("cluster-bomb").isEnabled());
        assertFalse(catalogue.get("cluster-bomb").isObtainable());
        assertTrue(catalogue.get("shadowstep").isObtainable());
    }

    @Test
    @DisplayName("the 3-to-1 reroll never gives an unimplemented augment, and never upgrades one")
    void rerollSkipsThem() {
        final AugmentReroll reroll = new AugmentReroll(catalogue::values);
        for (ItemRarity rarity : ItemRarity.values()) {
            for (AugmentReroll.Outcome outcome : reroll.candidates(rarity)) {
                assertTrue(outcome.augment().isImplemented(), outcome.augment().getId() + " at " + rarity);
            }
        }
        assertTrue(reroll.candidates(ItemRarity.LEGENDARY).stream()
                .anyMatch(outcome -> outcome.augment().getId().equals("shadowstep")));

        final List<SkillAugmentTier> identical = List.of(tier("wildfire", 1), tier("wildfire", 1),
                tier("wildfire", 1));
        assertNull(reroll.upgrade(identical), "three of an unimplemented augment don't upgrade it");
        final List<SkillAugmentTier> singleTier = List.of(tier("multishot", 1), tier("multishot", 1),
                tier("multishot", 1));
        assertNull(reroll.upgrade(singleTier), "a single-tier override has no tier to upgrade to");
        final List<SkillAugmentTier> tiered = List.of(tier("swiftness", 1), tier("swiftness", 1),
                tier("swiftness", 1));
        assertNotNull(reroll.upgrade(tiered));
    }

    @Test
    @DisplayName("the pedestal refuses an unimplemented crystal, on an empty item too")
    void pedestalRefuses() {
        assertNotNull(tier("cluster-bomb", 1).getSocketRefusal(List.of()));
        assertNotNull(tier("cluster-bomb", 1).unimplementedRefusal());
        assertNull(tier("shadowstep", 1).getSocketRefusal(List.of()));
        assertNull(tier("swiftness", 1).unimplementedRefusal());
    }

    @Test
    @DisplayName("an unimplemented crystal is refused on its own, with no item, and an implemented one isn't")
    void standaloneRefusal() {
        assertNotNull(tier("meteor", 1).getStandaloneRefusal());
        assertNull(tier("axe-mastery", 1).getStandaloneRefusal());
    }

    private SkillAugmentTier tier(String id, int tier) {
        return new SkillAugmentTier(catalogue.get(id), tier, NO_ITEMS);
    }
}
