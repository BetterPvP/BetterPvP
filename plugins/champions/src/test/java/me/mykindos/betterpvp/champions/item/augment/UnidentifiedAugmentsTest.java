package me.mykindos.betterpvp.champions.item.augment;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.ChampionsBindingsComponent;
import me.mykindos.betterpvp.champions.ChampionsHarness;
import me.mykindos.betterpvp.champions.item.ArmorFeature;
import me.mykindos.betterpvp.champions.item.WeaponsFeature;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.PlayerInteractionActor;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.duplication.NotDuplicableComponent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The unidentified augment of each rarity (CLANS-302) turns into a random Augment Crystal of its rarity on right click.
 */
@DisplayName("Unidentified augments")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnidentifiedAugmentsTest {

    private PluginHarness<Champions, ChampionsBindingsComponent> harness;
    private SkillAugmentRegistry augments;
    private UnidentifiedAugments unidentified;
    private ItemFactory itemFactory;
    private WorldMock world;
    private PlayerMock player;

    @BeforeAll
    void boot() {
        MockBukkitGaps.fillEntityGaps();
        harness = ChampionsHarness.bootBindings(WeaponsFeature.class, ArmorFeature.class, AugmentsFeature.class);
        augments = harness.getComponent().skillAugmentRegistry();
        unidentified = harness.getComponent().unidentifiedAugments();
        itemFactory = harness.getServices().itemFactory();
        world = harness.getServer().addSimpleWorld("arena");
        player = harness.join("Identifier");
        player.teleport(new Location(world, 0, 64, 0));
    }

    @AfterAll
    void stop() {
        harness.close();
    }

    @BeforeEach
    void emptyInventory() {
        player.getInventory().clear();
        world.getEntities().stream().filter(Item.class::isInstance).forEach(Entity::remove);
    }

    @Test
    @DisplayName("there is one per rarity, given by id, that the Mirror can't duplicate")
    void onePerRarity() {
        for (ItemRarity rarity : ItemRarity.values()) {
            final BaseItem item = harness.getServices().itemRegistry()
                    .getItem("champions:unidentified_augment_" + rarity.name().toLowerCase(Locale.ROOT));
            final UnidentifiedAugmentItem unidentifiedItem = assertInstanceOf(UnidentifiedAugmentItem.class, item,
                    rarity + " has no unidentified augment");
            assertEquals(rarity, unidentifiedItem.getRarity());
            assertSame(unidentifiedItem, unidentified.getItem(rarity));
            assertFalse(NotDuplicableComponent.isDuplicable(itemFactory.create(item)));
        }
    }

    @Test
    @DisplayName("the roll only gives crystals of the item's rarity, from the same pool as the 3-to-1 reroll, and can give each of them")
    void rollMatchesRarity() {
        final Random random = new Random(302);
        int rarities = 0;
        for (ItemRarity rarity : ItemRarity.values()) {
            final List<AugmentCrystalItem> pool = unidentified.pool(rarity);
            final List<AugmentCrystalItem> expected = augments.getObtainableAugments().stream()
                    .filter(augment -> augments.getState(augment).rerollWeight() > 0)
                    .flatMap(augment -> augments.getCrystals(augment).stream())
                    .filter(crystal -> crystal.getTier().getRarity() == rarity)
                    .toList();
            assertEquals(expected, pool);
            if (pool.isEmpty()) {
                continue;
            }
            rarities++;
            final Set<AugmentCrystalItem> seen = new HashSet<>();
            for (int i = 0; i < pool.size() * 500; i++) {
                final AugmentCrystalItem crystal = unidentified.roll(rarity, random).orElseThrow();
                assertEquals(rarity, crystal.getTier().getRarity(), crystal + " rolled for " + rarity);
                assertTrue(crystal.getTier().isObtainable());
                seen.add(crystal);
            }
            assertEquals(Set.copyOf(pool), seen, "not every " + rarity + " crystal can be rolled");
        }
        assertTrue(rarities >= 3, "the launch catalogue has crystals of several rarities");
    }

    @Test
    @DisplayName("identifying picks by reroll weight, so a reroll's unidentified augment keeps the reroll's odds")
    void rollUsesRerollWeight() {
        final ItemRarity rarity = ItemRarity.LEGENDARY;
        final List<AugmentCrystalItem> pool = unidentified.pool(rarity);
        final long total = pool.stream().mapToLong(crystal -> crystal.getTier().getState().rerollWeight()).sum();
        final int rolls = 100_000;
        final Random random = new Random(222);
        final Map<AugmentCrystalItem, Integer> seen = new HashMap<>();
        for (int i = 0; i < rolls; i++) {
            seen.merge(unidentified.roll(rarity, random).orElseThrow(), 1, Integer::sum);
        }
        for (AugmentCrystalItem crystal : pool) {
            final double expected = crystal.getTier().getState().rerollWeight() / (double) total;
            final double observed = seen.getOrDefault(crystal, 0) / (double) rolls;
            final double tolerance = 5 * Math.sqrt(expected * (1 - expected) / rolls) + 1e-4;
            assertEquals(expected, observed, tolerance, crystal.toString());
        }
    }

    @Test
    @DisplayName("right click swaps one item for a crystal of its rarity")
    void rightClickSwapsForCrystal() {
        hold(ItemRarity.COMMON, 2);

        final InteractionResult result = rightClick(ItemRarity.COMMON);

        assertInstanceOf(InteractionResult.Success.class, result);
        final ItemStack held = player.getInventory().getItemInMainHand();
        assertTrue(itemFactory.isItemOfType(held, unidentified.getItem(ItemRarity.COMMON)));
        assertEquals(1, held.getAmount(), "one item is used up");
        final AugmentCrystalItem crystal = onlyCrystal();
        assertEquals(ItemRarity.COMMON, crystal.getTier().getRarity());
    }

    @Test
    @DisplayName("identifying the last of a stack puts the crystal in the player's hand")
    void lastOfStack() {
        hold(ItemRarity.UNCOMMON, 1);

        assertInstanceOf(InteractionResult.Success.class, rightClick(ItemRarity.UNCOMMON));

        final Optional<ItemInstance> held = itemFactory.fromItemStack(player.getInventory().getItemInMainHand());
        final AugmentCrystalItem crystal = assertInstanceOf(AugmentCrystalItem.class,
                held.orElseThrow().getBaseItem());
        assertEquals(ItemRarity.UNCOMMON, crystal.getTier().getRarity());
    }

    @Test
    @DisplayName("with a full inventory the crystal is dropped at the player")
    void fullInventoryDrops() {
        hold(ItemRarity.COMMON, 2);
        // Every slot, armour and off hand too, since MockBukkit's addItem also fills those
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (slot != player.getInventory().getHeldItemSlot()) {
                player.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
            }
        }

        assertInstanceOf(InteractionResult.Success.class, rightClick(ItemRarity.COMMON));

        assertEquals(1, player.getInventory().getItemInMainHand().getAmount());
        final List<Item> dropped = world.getEntities().stream()
                .filter(Item.class::isInstance).map(Item.class::cast).toList();
        assertEquals(1, dropped.size(), "the crystal is dropped");
        final BaseItem droppedItem = itemFactory.fromItemStack(dropped.getFirst().getItemStack())
                .orElseThrow().getBaseItem();
        assertEquals(ItemRarity.COMMON, assertInstanceOf(AugmentCrystalItem.class, droppedItem).getTier().getRarity());
    }

    @Test
    @DisplayName("a rarity with no augments tells the player and keeps the item")
    void emptyPoolKeepsItem() {
        final ItemRarity rarity = ItemRarity.COMMON;
        final List<SkillAugment> ofRarity = augments.getObtainableAugments().stream()
                .filter(augment -> augments.getCrystals(augment).stream()
                        .anyMatch(crystal -> crystal.getTier().getRarity() == rarity))
                .toList();
        assertFalse(ofRarity.isEmpty());
        // The pool is read when the item is used, so taking these augments out of the game empties it
        ofRarity.forEach(augment -> augments.setImplemented(augment, false));
        try {
            assertTrue(unidentified.pool(rarity).isEmpty());
            hold(rarity, 1);
            while (player.nextMessage() != null) {
                // Drop earlier messages
            }

            assertInstanceOf(InteractionResult.Fail.class, rightClick(rarity));

            final ItemStack held = player.getInventory().getItemInMainHand();
            assertTrue(itemFactory.isItemOfType(held, unidentified.getItem(rarity)), "the item is kept");
            assertEquals(1, held.getAmount());
            assertNotNull(player.nextComponentMessage(), "the player is told");
            for (ItemStack stack : player.getInventory().getContents()) {
                if (stack != null && !stack.isEmpty()) {
                    assertFalse(itemFactory.fromItemStack(stack).map(ItemInstance::getBaseItem)
                            .filter(AugmentCrystalItem.class::isInstance).isPresent(), "no crystal was given");
                }
            }
        } finally {
            ofRarity.forEach(augment -> augments.setImplemented(augment, true));
        }
    }

    private void hold(ItemRarity rarity, int amount) {
        final ItemStack stack = itemFactory.create(unidentified.getItem(rarity)).createItemStack();
        stack.setAmount(amount);
        player.getInventory().setItemInMainHand(stack);
    }

    /** Runs the item's right click ability as the interaction pipeline does for a player holding it. */
    private InteractionResult rightClick(ItemRarity rarity) {
        final UnidentifiedAugmentItem item = unidentified.getItem(rarity);
        final Interaction ability = item.getComponent(InteractionContainerComponent.class).orElseThrow()
                .getChain().getRoots().getFirst().getInteraction();
        final ItemStack held = player.getInventory().getItemInMainHand();
        final InteractionContext context = new InteractionContext();
        context.startExecution();
        final PlayerInteractionActor actor = new PlayerInteractionActor(player, harness.client(player),
                harness.getServices().energyService(), harness.getServices().effectManager());
        return ability.execute(actor, context, itemFactory.fromItemStack(held).orElseThrow(), held);
    }

    private AugmentCrystalItem onlyCrystal() {
        AugmentCrystalItem found = null;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            final BaseItem item = itemFactory.fromItemStack(stack).orElseThrow().getBaseItem();
            if (item instanceof AugmentCrystalItem crystal) {
                assertNull(found, "more than one crystal was given");
                assertEquals(1, stack.getAmount());
                found = crystal;
            }
        }
        assertNotNull(found, "no crystal was given");
        return found;
    }
}
