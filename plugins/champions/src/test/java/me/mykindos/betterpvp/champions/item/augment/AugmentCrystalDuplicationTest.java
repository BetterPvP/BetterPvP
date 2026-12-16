package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsBindingsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.item.ArmorFeature;
import me.mykindos.betterpvp.champions.item.WeaponsFeature;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.duplication.NotDuplicableComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Mirror of Kalandra must not duplicate Augment Crystals, though it still duplicates the weapons and armour they are
 * socketed in (CLANS-221). Duplication recipes ask {@link NotDuplicableComponent}.
 */
@DisplayName("Duplicating Augment Crystals")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AugmentCrystalDuplicationTest {

    private PluginHarness<Champions, ChampionsBindingsComponent> harness;
    private SkillAugmentRegistry augments;
    private ItemFactory itemFactory;

    @BeforeAll
    void boot() {
        harness = ChampionsHarness.bootBindings(WeaponsFeature.class, ArmorFeature.class, AugmentsFeature.class);
        augments = harness.getComponent().skillAugmentRegistry();
        itemFactory = harness.getServices().itemFactory();
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    @Test
    @DisplayName("every Augment Crystal is refused, with a message")
    void everyCrystalIsRefused() {
        int crystals = 0;
        for (SkillAugment augment : augments.getAugments()) {
            for (AugmentCrystalItem crystal : augments.getCrystals(augment)) {
                final ItemInstance instance = itemFactory.create(crystal);
                assertFalse(NotDuplicableComponent.isDuplicable(instance), crystal + " is duplicable");
                final TranslatableComponent refusal = assertInstanceOf(TranslatableComponent.class,
                        NotDuplicableComponent.refusal(instance));
                assertEquals("core.item.duplication.refused", refusal.key());
                crystals++;
            }
        }
        assertTrue(crystals > 0, "no crystals were registered");
    }

    @Test
    @DisplayName("a weapon with crystals socketed stays duplicable, and a copy keeps its sockets")
    void aSocketedWeaponStaysDuplicable() {
        final AugmentCrystalItem crystal = crystal("swiftness", 2);
        final ItemInstance axe = itemFactory.create(harness.getServices().itemRegistry().getItem("core:standard_axe"))
                .withComponent(new SocketableContainerComponent(4, 4, List.of(crystal.getTier(), crystal.getTier())));

        assertTrue(NotDuplicableComponent.isDuplicable(axe));
        assertNull(NotDuplicableComponent.refusal(axe));

        // A duplication recipe copies the item's components, sockets included
        final ItemInstance copy = itemFactory.create(axe.getBaseItem())
                .withComponent(axe.getComponent(SocketableContainerComponent.class).orElseThrow().copy());
        assertTrue(NotDuplicableComponent.isDuplicable(copy));
        assertEquals(2, copy.getComponent(SocketableContainerComponent.class).orElseThrow().count(crystal.getTier()));
    }

    private AugmentCrystalItem crystal(String id, int tier) {
        final SkillAugment augment = augments.getAugment(id).orElseThrow();
        return augments.getCrystals(augment).get(tier - 1);
    }
}
