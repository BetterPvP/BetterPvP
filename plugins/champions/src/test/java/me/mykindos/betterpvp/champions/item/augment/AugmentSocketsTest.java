package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.item.ArmorFeature;
import me.mykindos.betterpvp.champions.item.WeaponsFeature;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroup;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.serialization.RuneContainerSerializer;
import me.mykindos.betterpvp.core.item.model.ArmorItem;
import me.mykindos.betterpvp.core.item.model.WeaponItem;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Augment Crystals share the rune sockets of every Champions weapon and armour piece, several copies at a time.
 */
@DisplayName("Augments in rune sockets")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AugmentSocketsTest {

    private static final NamespacedKey RUNE_KEY = new NamespacedKey("core", "test_rune");

    private PluginHarness<Champions, ChampionsComponent> harness;
    private SkillAugmentRegistry augments;

    @BeforeAll
    void boot() {
        harness = ChampionsHarness.boot(WeaponsFeature.class, ArmorFeature.class, AugmentsFeature.class);
        augments = harness.getComponent().skillAugmentRegistry();
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    @Test
    @DisplayName("the augment resolver is one instance in the Champions graph")
    void resolverIsWired() {
        assertSame(harness.getComponent().augmentResolver(), harness.getComponent().augmentResolver());
    }

    @Test
    @DisplayName("every Champions weapon and armour piece has sockets that Attunement can roll")
    void everyWeaponAndArmourPieceHasSockets() {
        final Collection<BaseItem> items = harness.getServices().itemRegistry().getItems().values();
        final Set<String> socketed = items.stream()
                .filter(item -> item instanceof WeaponItem || item instanceof ArmorItem)
                .peek(item -> assertTrue(item.getComponent(SocketableContainerComponent.class).isPresent(),
                        item.getClass().getSimpleName() + " has a socket container"))
                .map(item -> item.getClass().getSimpleName())
                .collect(Collectors.toSet());

        for (String name : List.of("AncientSword", "AncientAxe", "PowerSword", "PowerAxe", "StandardSword",
                "StandardAxe", "BoosterSword", "BoosterAxe", "Bow", "ReinforcedKnightHelmet",
                "ReinforcedAssassinChestplate", "ReinforcedMageLeggings", "ReinforcedWarlockBoots")) {
            assertTrue(socketed.contains(name), name + " is a socketed weapon or armour piece");
        }
    }

    @Test
    @DisplayName("an augment allows duplicates and is shown in a socket by name and tier, in its rarity colour")
    void augmentsAllowDuplicatesAndShowTheirRarity() {
        final SkillAugmentTier swiftness = tier("swiftness", 4);

        assertTrue(swiftness.allowsDuplicates());
        assertEquals(swiftness.getRarity().getColor(), swiftness.getSocketColor());
        assertNotEquals(tier("swiftness", 1).getSocketColor(), swiftness.getSocketColor());

        // The crystal's name wraps the socketed name; the socket shows the augment alone
        final TranslatableComponent crystalName = (TranslatableComponent) swiftness.getDisplayName();
        assertEquals("champions.augment.crystal.name", crystalName.key());
        assertEquals(swiftness.getSocketedName(), crystalName.arguments().getFirst().asComponent());
    }

    @Test
    @DisplayName("an axe with 4 sockets holds 4 identical augments, or any mix with a rune, through a save and load")
    void fourSocketsSurviveSaveAndLoad() {
        final SkillAugmentTier swiftness = tier("swiftness", 4);
        final SkillAugmentTier mastery = tier("axe-mastery", 2);
        final Socketable rune = rune();
        final SocketableRegistry registry = mock(SocketableRegistry.class);
        when(registry.getRune(any())).thenAnswer(invocation -> {
            final NamespacedKey key = invocation.getArgument(0);
            if (key.equals(RUNE_KEY)) {
                return Optional.of(rune);
            }
            return augments.getTier(key).map(Socketable.class::cast);
        });
        final RuneContainerSerializer serializer = new RuneContainerSerializer(registry);
        final BaseItem axe = harness.getServices().itemRegistry().getItem("core:standard_axe");

        for (List<Socketable> held : List.of(
                List.<Socketable>of(swiftness, swiftness, swiftness, swiftness),
                List.of(rune, swiftness, mastery, swiftness),
                List.of(mastery, mastery, rune, mastery))) {
            final SocketableContainerComponent container = new SocketableContainerComponent(4, 4, held);
            held.forEach(socketable -> assertTrue(socketable.canApply(axe), socketable + " goes on an axe"));

            final PersistentDataContainer saved = ItemStack.of(Material.IRON_AXE).getItemMeta()
                    .getPersistentDataContainer();
            serializer.serialize(container, saved);
            final SocketableContainerComponent loaded = serializer.deserialize(mock(ItemInstance.class), saved);

            assertEquals(held, loaded.getSocketables());
            assertEquals(container, loaded);
            assertFalse(loaded.hasAvailableSockets());
            assertTrue(loaded.getUnknownRunes().isEmpty());
            assertTrue(loaded.hasRune(rune) == held.contains(rune), "rune handlers still find the rune");
        }
    }

    private SkillAugmentTier tier(String id, int tier) {
        return augments.getTier(augments.getAugment(id).orElseThrow().socketableKey(tier)).orElseThrow();
    }

    private static Socketable rune() {
        return new Socketable() {
            @Override
            public @NotNull NamespacedKey getKey() {
                return RUNE_KEY;
            }

            @Override
            public @NotNull String getName() {
                return "Test Rune";
            }

            @Override
            public @NotNull String getDescription() {
                return "";
            }

            @Override
            public @NotNull Collection<@NotNull SocketableGroup> getGroups() {
                return List.of();
            }

            @Override
            public boolean canApply(me.mykindos.betterpvp.core.item.@NotNull Item item) {
                return true;
            }
        };
    }
}
