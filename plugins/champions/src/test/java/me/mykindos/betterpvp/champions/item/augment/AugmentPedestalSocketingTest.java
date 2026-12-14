package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsBindingsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.item.ArmorFeature;
import me.mykindos.betterpvp.champions.item.WeaponsFeature;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.imbuement.SocketableImbuementRecipe;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableGroup;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.serialization.RuneContainerSerializer;
import net.kyori.adventure.text.Component;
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
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Socketing Augment Crystals at the Imbuement Pedestal (CLANS-214), through the same recipe the pedestal registers
 * for every item and socketable. The items are matched as instances, because this harness doesn't save components
 * to item stacks.
 */
@DisplayName("Socketing Augment Crystals at the Imbuement Pedestal")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AugmentPedestalSocketingTest {

    private PluginHarness<Champions, ChampionsBindingsComponent> harness;
    private SkillAugmentRegistry augments;
    private UnidentifiedAugments unidentified;
    private ItemFactory itemFactory;

    @BeforeAll
    void boot() {
        harness = ChampionsHarness.bootBindings(WeaponsFeature.class, ArmorFeature.class, AugmentsFeature.class);
        augments = harness.getComponent().skillAugmentRegistry();
        unidentified = harness.getComponent().unidentifiedAugments();
        itemFactory = harness.getServices().itemFactory();
        // Which skills an item is used with decides which crystals it takes
        harness.getComponent().skillManager().loadSkills();
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    @Test
    @DisplayName("four identical crystals fill all four sockets of an axe, and a fifth is refused for want of a socket")
    void fourIdenticalCrystalsFillAnAxe() {
        final BaseItem axe = item("core:standard_axe");
        final AugmentCrystalItem crystal = crystal("swiftness", 4);
        final SocketableImbuementRecipe recipe = new SocketableImbuementRecipe(itemFactory, axe, crystal);
        ItemInstance socketed = socketedItem(axe, 4);

        for (int copy = 1; copy <= 4; copy++) {
            final ItemInstance crystalInstance = itemFactory.create(crystal);
            assertTrue(recipe.matches(List.of(crystalInstance, socketed)), "crystal " + copy + " matches");
            assertNull(SocketableImbuementRecipe.refusal(List.of(crystalInstance, socketed)));
            socketed = recipe.applyRuneToItems(List.of(crystalInstance, socketed));
        }

        final SocketableContainerComponent container = container(socketed);
        assertEquals(4, container.count(crystal.getTier()));
        assertFalse(container.hasAvailableSockets());

        final ItemInstance fifth = itemFactory.create(crystal);
        assertFalse(recipe.matches(List.of(fifth, socketed)));
        assertKey("core.block.imbuement.socket.no_free_socket",
                SocketableImbuementRecipe.refusal(List.of(fifth, socketed)));
    }

    @Test
    @DisplayName("a second behaviour override is refused with a message naming both, even another copy of the same one")
    void aConflictingOverrideIsRefused() {
        final BaseItem bow = bow();
        final AugmentCrystalItem multishot = crystal("multishot", 1);
        final AugmentCrystalItem chain = crystal("chain", 1);
        final AugmentCrystalItem swiftness = crystal("swiftness", 1);
        final ItemInstance withOverride = socketedItem(bow, 4, multishot.getTier());

        for (AugmentCrystalItem second : List.of(chain, multishot)) {
            final ItemInstance crystalInstance = itemFactory.create(second);
            assertFalse(new SocketableImbuementRecipe(itemFactory, bow, second)
                    .matches(List.of(crystalInstance, withOverride)), second + " is refused");

            final Component refusal = SocketableImbuementRecipe.refusal(List.of(withOverride, crystalInstance));
            final TranslatableComponent message = assertKey("champions.augment.socket.override_conflict", refusal);
            assertEquals(second.getTier().getSocketedName(), message.arguments().get(0).asComponent());
            assertEquals(multishot.getTier().getSocketedName(), message.arguments().get(1).asComponent());
        }

        // Level and stat augments still go next to an override
        assertTrue(new SocketableImbuementRecipe(itemFactory, bow, swiftness)
                .matches(List.of(itemFactory.create(swiftness), withOverride)));
        // And an override goes on an item that only holds stat augments
        assertTrue(new SocketableImbuementRecipe(itemFactory, bow, chain)
                .matches(List.of(itemFactory.create(chain), socketedItem(bow, 4, swiftness.getTier()))));
    }

    @Test
    @DisplayName("after a save and load, a bow mixing a rune, repeated augments and an override still refuses the rune and a second override, and takes another copy")
    void mixedSocketsKeepTheirRulesThroughSaveAndLoad() {
        final BaseItem bow = bow();
        final Socketable rune = rune();
        final SkillAugmentTier swiftness = crystal("swiftness", 2).getTier();
        final SkillAugmentTier multishot = crystal("multishot", 1).getTier();
        final SocketableRegistry registry = mock(SocketableRegistry.class);
        when(registry.getRune(any())).thenAnswer(invocation -> {
            final NamespacedKey key = invocation.getArgument(0);
            return key.equals(rune.getKey()) ? Optional.of(rune) : augments.getTier(key).map(Socketable.class::cast);
        });
        final RuneContainerSerializer serializer = new RuneContainerSerializer(registry);
        final List<Socketable> held = List.of(rune, swiftness, multishot, swiftness);

        final PersistentDataContainer saved = ItemStack.of(Material.BOW).getItemMeta().getPersistentDataContainer();
        serializer.serialize(new SocketableContainerComponent(5, 5, held), saved);
        final SocketableContainerComponent loaded = serializer.deserialize(mock(ItemInstance.class), saved);
        assertEquals(held, loaded.getSocketables(), "the order and every copy survive");
        assertTrue(loaded.hasAvailableSockets());
        final ItemInstance target = itemFactory.create(bow).withComponent(loaded);

        assertKey("core.block.imbuement.socket.duplicate", SocketableImbuementRecipe.refusal(rune, target));
        assertNull(SocketableImbuementRecipe.refusal(swiftness, target), "a third Swiftness goes in");
        assertNull(SocketableImbuementRecipe.refusal(crystal("efficiency", 1).getTier(), target));
        for (String override : List.of("multishot", "chain")) {
            assertKey("champions.augment.socket.override_conflict",
                    SocketableImbuementRecipe.refusal(crystal(override, 1).getTier(), target));
        }
    }

    private static Socketable rune() {
        final NamespacedKey key = new NamespacedKey("core", "test_rune");
        return new Socketable() {
            @Override
            public @NotNull NamespacedKey getKey() {
                return key;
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
            public boolean canApply(@NotNull Item item) {
                return true;
            }
        };
    }

    @Test
    @DisplayName("a crystal whose behaviour isn't in the game yet is refused, even on an empty item it targets")
    void anUnimplementedOverrideIsRefused() {
        final BaseItem bow = bow();
        final AugmentCrystalItem bomb = crystal("cluster-bomb", 1);
        // Every override has its behaviour bound now (CLANS-228), so this one stands in for the next that doesn't
        final SkillAugment augment = bomb.getTier().getAugment();
        augments.setImplemented(augment, false);
        try {
            final ItemInstance crystalInstance = itemFactory.create(bomb);
            final ItemInstance empty = socketedItem(bow, 4);

            assertTrue(bomb.getSocketable().canApply(bow), "Cluster Bomb targets bows");
            assertFalse(new SocketableImbuementRecipe(itemFactory, bow, bomb).matches(List.of(crystalInstance, empty)));
            final TranslatableComponent message = assertKey("champions.augment.socket.unimplemented",
                    SocketableImbuementRecipe.refusal(List.of(empty, crystalInstance)));
            assertEquals(bomb.getTier().getSocketedName(), message.arguments().get(0).asComponent());
        } finally {
            augments.setImplemented(augment, true);
        }
    }

    @Test
    @DisplayName("a crystal only goes on the items its augment can target")
    void crystalsOnlyGoOnItemsTheyTarget() {
        final BaseItem axe = item("core:standard_axe");
        final BaseItem sword = item("core:standard_sword");
        final BaseItem assassinArmor = armor("ReinforcedAssassinChestplate");
        final BaseItem knightArmor = armor("ReinforcedKnightHelmet");

        // Weapon crystals: only weapons of the type they target
        assertAccepts(crystal("axe-mastery", 1), axe);
        assertRefuses(crystal("axe-mastery", 1), sword);
        assertRefuses(crystal("multishot", 1), assassinArmor);
        // Armour crystals: only armour
        assertAccepts(crystal("passive-mastery", 1), knightArmor);
        assertRefuses(crystal("passive-mastery", 1), axe);
        // Skill-specific overrides: only items that can use the skill
        assertAccepts(crystal("shadowstep", 1), axe);
        assertRefuses(crystal("shadowstep", 1), sword);
        assertAccepts(crystal("ambush", 1), assassinArmor);
        assertRefuses(crystal("ambush", 1), knightArmor);
        // Crystals for any slot
        assertAccepts(crystal("swiftness", 1), sword);
        assertAccepts(crystal("swiftness", 1), knightArmor);
    }

    @Test
    @DisplayName("a crystal is refused, with a message naming it, on an item none of whose skills it could change")
    void crystalsThatCouldChangeNothingAreRefused() {
        final BaseItem axe = item("core:standard_axe");
        final BaseItem sword = item("core:standard_sword");
        final BaseItem bow = bow();

        // Multishot changes skills on the shared projectile path: Phantom Blade and Flesh Hook on swords,
        // Skullsplitter and the mage's Fire Blast, Ice Prison and Lightning Orb on axes, and the assassin's prepared
        // arrows on bows
        final AugmentCrystalItem multishot = crystal("multishot", 1);
        assertAccepts(multishot, sword);
        assertAccepts(multishot, axe);
        assertAccepts(multishot, bow);

        // Echo doesn't recast prepared arrows, the only bow skills on interactions so far
        final AugmentCrystalItem echo = crystal("echo", 1);
        assertAccepts(echo, axe);
        assertUnusable(echo, bow);

        // It fits a bow, as every active augment does; it would just do nothing there
        assertTrue(echo.getSocketable().canApply(bow));

        // A skill-specific override with no behaviour bound is refused as unimplemented instead, before this check: see
        // anUnimplementedOverrideIsRefused

        // Level and stat augments change every skill they apply to
        assertAccepts(crystal("bow-mastery", 1), bow);
        assertAccepts(crystal("swiftness", 1), axe);
    }

    private void assertUnusable(AugmentCrystalItem crystal, BaseItem holder) {
        final ItemInstance target = socketedItem(holder, 1);
        final ItemInstance crystalInstance = itemFactory.create(crystal);
        assertFalse(new SocketableImbuementRecipe(itemFactory, holder, crystal)
                .matches(List.of(crystalInstance, target)), crystal + " is refused");
        final TranslatableComponent message = assertKey("champions.augment.socket.no_skill",
                SocketableImbuementRecipe.refusal(List.of(crystalInstance, target)));
        assertEquals(crystal.getTier().getSocketedName(), message.arguments().getFirst().asComponent());
    }

    @Test
    @DisplayName("a crystal warns that it is used up and can't be removed before it is socketed")
    void crystalsWarnBeforeSocketing() {
        final SkillAugmentTier tier = crystal("swiftness", 2).getTier();
        final List<Component> warning = tier.getSocketWarning();

        assertEquals(2, warning.size());
        assertKey("champions.augment.socket.warning.1", warning.get(0));
        assertKey("champions.augment.socket.warning.2", warning.get(1));
        assertEquals(tier.getSocketedName(), ((TranslatableComponent) warning.get(0)).arguments().getFirst().asComponent());
    }

    private void assertAccepts(AugmentCrystalItem crystal, BaseItem holder) {
        final ItemInstance target = socketedItem(holder, 1);
        assertTrue(crystal.getSocketable().canApply(holder), crystal + " goes on " + holder.getClass().getSimpleName());
        assertNull(SocketableImbuementRecipe.refusal(List.of(itemFactory.create(crystal), target)));
    }

    @Test
    @DisplayName("three Augment Crystals reroll at the pedestal into an unidentified augment no lower than the lowest, after showing the odds")
    void threeCrystalsReroll() {
        final AugmentRerollImbuementRecipe recipe = new AugmentRerollImbuementRecipe(itemFactory, augments,
                unidentified, new SplittableRandom(222));
        final List<ItemInstance> placed = List.of(itemFactory.create(crystal("swiftness", 2)),
                itemFactory.create(crystal("pierce", 1)), itemFactory.create(crystal("meteor", 1)));

        assertTrue(recipe.matches(placed));
        assertFalse(recipe.matches(placed.subList(0, 2)), "two crystals are not enough");
        assertFalse(recipe.matches(List.of(placed.get(0), placed.get(1), placed.get(2),
                itemFactory.create(crystal("chain", 1)))), "four crystals are too many");
        assertFalse(recipe.matches(List.of(placed.get(0), placed.get(1), itemFactory.create(item("core:standard_axe")))),
                "only crystals reroll");

        final List<Component> confirmation = recipe.getConfirmation(placed);
        assertEquals(4, confirmation.size());
        assertKey("champions.augment.reroll.consumed", confirmation.get(0));
        assertKey("champions.augment.reroll.unidentified", confirmation.get(1));
        final Component floor = assertKey("champions.augment.reroll.floor", confirmation.get(2))
                .arguments().getFirst().asComponent();
        assertKey("core.item.rarity.uncommon", floor);
        assertEquals(ItemRarity.UNCOMMON.getColor(), floor.color(), "the rarity's name is translated in its colour");
        assertKey("champions.augment.reroll.odds", confirmation.get(3));

        final Set<ItemRarity> seen = EnumSet.noneOf(ItemRarity.class);
        for (int i = 0; i < 200; i++) {
            final UnidentifiedAugmentItem result = assertInstanceOf(UnidentifiedAugmentItem.class,
                    recipe.createResult(placed).getBaseItem(), "a reroll gives an unidentified augment");
            assertTrue(result.getRarity().isAtLeast(ItemRarity.UNCOMMON), result + " is below the Uncommon floor");
            assertTrue(augments.getReroll().odds(placed.stream()
                    .map(item -> ((AugmentCrystalItem) item.getBaseItem()).getTier()).toList())
                    .containsKey(result.getRarity()), result + " is a rarity the odds don't show");
            assertFalse(unidentified.pool(result.getRarity()).isEmpty(), result + " can't be identified");
            seen.add(result.getRarity());
        }
        assertTrue(seen.contains(ItemRarity.UNCOMMON));
    }

    @Test
    @DisplayName("three identical crystals show the upgrade they make, and make it as a known crystal")
    void threeIdenticalCrystalsUpgrade() {
        final AugmentRerollImbuementRecipe recipe = new AugmentRerollImbuementRecipe(itemFactory, augments,
                unidentified, new SplittableRandom(1));
        final List<ItemInstance> placed = List.of(itemFactory.create(crystal("potency", 2)),
                itemFactory.create(crystal("potency", 2)), itemFactory.create(crystal("potency", 2)));

        final List<Component> confirmation = recipe.getConfirmation(placed);
        assertEquals(2, confirmation.size());
        assertKey("champions.augment.reroll.upgrade", confirmation.get(1));
        assertEquals(crystal("potency", 3), recipe.createResult(placed).getBaseItem());
    }

    private void assertRefuses(AugmentCrystalItem crystal, BaseItem holder) {
        final ItemInstance target = socketedItem(holder, 1);
        assertFalse(crystal.getSocketable().canApply(holder), crystal + " stays off " + holder.getClass().getSimpleName());
        assertKey("core.block.imbuement.socket.wrong_item",
                SocketableImbuementRecipe.refusal(List.of(itemFactory.create(crystal), target)));
    }

    private static TranslatableComponent assertKey(String key, Component component) {
        final TranslatableComponent translatable = assertInstanceOf(TranslatableComponent.class, component);
        assertEquals(key, translatable.key());
        return translatable;
    }

    private ItemInstance socketedItem(BaseItem holder, int sockets, Socketable... held) {
        return itemFactory.create(holder).withComponent(new SocketableContainerComponent(sockets, 4, List.of(held)));
    }

    private static SocketableContainerComponent container(ItemInstance item) {
        return item.getComponent(SocketableContainerComponent.class).orElseThrow();
    }

    private BaseItem item(String key) {
        return harness.getServices().itemRegistry().getItem(key);
    }

    private BaseItem bow() {
        return harness.getServices().itemRegistry().getItems().entrySet().stream()
                .filter(entry -> entry.getKey().getKey().equals("bow"))
                .map(java.util.Map.Entry::getValue)
                .findFirst()
                .orElseThrow();
    }

    private BaseItem armor(String className) {
        return harness.getServices().itemRegistry().getItems().values().stream()
                .filter(item -> item.getClass().getSimpleName().equals(className))
                .findFirst()
                .orElseThrow();
    }

    private AugmentCrystalItem crystal(String id, int tier) {
        final SkillAugment augment = augments.getAugment(id).orElseThrow();
        return augments.getCrystals(augment).get(tier - 1);
    }
}
