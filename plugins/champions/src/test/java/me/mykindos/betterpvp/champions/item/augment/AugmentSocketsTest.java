package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsBindingsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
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
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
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
import java.util.Locale;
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

    private PluginHarness<Champions, ChampionsBindingsComponent> harness;
    private SkillAugmentRegistry augments;

    @BeforeAll
    void boot() {
        harness = ChampionsHarness.bootBindings(WeaponsFeature.class, ArmorFeature.class, AugmentsFeature.class);
        augments = harness.getComponent().skillAugmentRegistry();
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(AugmentSocketsTest.class.getClassLoader(),
                "translations.champions");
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

    @Test
    @DisplayName("copies of a level or stat augment show their stacked effect in the item's lore")
    void stackedCopiesShowTheirTotal() {
        // Level bonuses add up
        assertLore(List.of("[✔] Axe Mastery II", "Your equipped axe skill gains 2 levels."), "axe-mastery", 2, 1);
        assertLore(List.of("[✔] Axe Mastery II ×2", "Your equipped axe skill gains 4 levels."), "axe-mastery", 2, 2);
        assertLore(List.of("[✔] Axe Mastery II ×4", "Your equipped axe skill gains 8 levels."), "axe-mastery", 2, 4);

        // Increases add up: 2 × 15% and 4 × 15%
        assertLore(List.of("[✔] Potency III ×2", "Skills deal 30% more damage."), "potency", 3, 2);
        assertLore(List.of("[✔] Potency III ×4", "Skills deal 60% more damage."), "potency", 3, 4);

        // Reductions multiply: 1 − 0.8² and 1 − 0.8⁴
        assertLore(List.of("[✔] Swiftness IV", "Skill cooldowns are 20% shorter."), "swiftness", 4, 1);
        assertLore(List.of("[✔] Swiftness IV ×2", "Skill cooldowns are 36% shorter."), "swiftness", 4, 2);
        assertLore(List.of("[✔] Swiftness IV ×4", "Skill cooldowns are 59.04% shorter."), "swiftness", 4, 4);
    }

    @Test
    @DisplayName("the stacked lore matches what the stat modifier applies in game")
    void stackedValuesMatchTheStatModifier() {
        final SkillAugmentTier swiftness = tier("swiftness", 4);
        final AugmentContext four = AugmentContext.of(List.of(swiftness, swiftness, swiftness, swiftness));
        final double multiplier = AugmentStatModifier.modification(four,
                SkillStat.COOLDOWN).multiplier();

        assertEquals(1 - multiplier, swiftness.stackedValues(4).getFirst(), 1e-9);
        assertEquals(8.0, tier("axe-mastery", 2).stackedValues(4).getFirst());
        // Behaviour overrides don't stack, so they keep one copy's values
        assertEquals(tier("multishot", 1).stackedValues(1), tier("multishot", 1).stackedValues(3));
    }

    private void assertLore(List<String> expected, String id, int tier, int copies) {
        final SkillAugmentTier augment = tier(id, tier);
        final SocketableContainerComponent container = new SocketableContainerComponent(copies, copies,
                java.util.Collections.nCopies(copies, augment));
        final List<String> lines = container.getLines(mock(ItemInstance.class)).stream()
                .map(line -> PlainTextComponentSerializer.plainText()
                        .serialize(Translations.render(line, Locale.ENGLISH)))
                .toList();
        assertEquals(expected, lines);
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
