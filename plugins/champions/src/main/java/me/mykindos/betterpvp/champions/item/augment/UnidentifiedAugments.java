package me.mykindos.betterpvp.champions.item.augment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

/**
 * The unidentified augments (CLANS-302): one {@link UnidentifiedAugmentItem} per {@link ItemRarity}, given by id as
 * {@code champions:unidentified_augment_<rarity>}, such as {@code champions:unidentified_augment_epic}.
 * <p>
 * Identifying one picks uniformly among every crystal (augment and tier) of its rarity that players can get, read
 * from the augment catalogue at that moment, so augments added later join the pool by themselves.
 */
@Singleton
public class UnidentifiedAugments {

    private static final String PREFIX = "champions.prefix.augment";

    private final SkillAugmentRegistry augments;
    private final ItemRegistry itemRegistry;
    private final ItemFactory itemFactory;
    private final Map<ItemRarity, UnidentifiedAugmentItem> items = new EnumMap<>(ItemRarity.class);

    @Inject
    UnidentifiedAugments(SkillAugmentRegistry augments, ItemRegistry itemRegistry, ItemFactory itemFactory) {
        this.augments = augments;
        this.itemRegistry = itemRegistry;
        this.itemFactory = itemFactory;
    }

    /**
     * @return the item key of the unidentified augment of {@code rarity}
     */
    public static @NotNull NamespacedKey key(@NotNull ItemRarity rarity) {
        return new NamespacedKey(SkillAugment.NAMESPACE,
                "unidentified_augment_" + rarity.name().toLowerCase(Locale.ROOT));
    }

    /**
     * Registers the unidentified augment of every rarity that isn't registered yet.
     */
    public void register() {
        for (ItemRarity rarity : ItemRarity.values()) {
            if (!items.containsKey(rarity)) {
                final UnidentifiedAugmentItem item = new UnidentifiedAugmentItem(rarity, this);
                itemRegistry.registerItem(key(rarity), item);
                items.put(rarity, item);
            }
        }
    }

    /**
     * @return the registered unidentified augment of every rarity
     */
    public @NotNull Map<ItemRarity, UnidentifiedAugmentItem> getItems() {
        return Collections.unmodifiableMap(items);
    }

    /**
     * @return the unidentified augment of {@code rarity}
     * @throws IllegalStateException if they aren't registered yet
     */
    public @NotNull UnidentifiedAugmentItem getItem(@NotNull ItemRarity rarity) {
        final UnidentifiedAugmentItem item = items.get(rarity);
        if (item == null) {
            throw new IllegalStateException("Unidentified augments aren't registered");
        }
        return item;
    }

    /**
     * @return every crystal identifying an augment of {@code rarity} can give: each tier of rarity {@code rarity} of
     * every augment players can get
     */
    public @NotNull List<AugmentCrystalItem> pool(@NotNull ItemRarity rarity) {
        return augments.getObtainableAugments().stream()
                .flatMap(augment -> augments.getCrystals(augment).stream())
                .filter(crystal -> crystal.getTier().getRarity() == rarity)
                .toList();
    }

    /**
     * @return a crystal picked uniformly from {@link #pool(ItemRarity)}, or empty when the pool is
     */
    public @NotNull Optional<AugmentCrystalItem> roll(@NotNull ItemRarity rarity, @NotNull RandomGenerator random) {
        final List<AugmentCrystalItem> pool = pool(rarity);
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(pool.get(random.nextInt(pool.size())));
    }

    /**
     * Identifies the unidentified augment of {@code rarity} that {@code player} holds in their main hand.
     */
    public @NotNull Optional<AugmentCrystalItem> identify(@NotNull Player player, @NotNull ItemRarity rarity) {
        return identify(player, rarity, ThreadLocalRandom.current());
    }

    /**
     * Identifies the unidentified augment of {@code rarity} that {@code player} holds in their main hand: one of the
     * stack is used up and a crystal rolled from its rarity's pool takes its place, dropped at the player when their
     * inventory is full. When the rarity has no crystals the player is told and keeps the item.
     *
     * @return the crystal given, or empty when nothing changed
     */
    public @NotNull Optional<AugmentCrystalItem> identify(@NotNull Player player, @NotNull ItemRarity rarity,
                                                          @NotNull RandomGenerator random) {
        final ItemStack held = player.getInventory().getItemInMainHand();
        if (held.isEmpty() || !itemFactory.isItemOfType(held, getItem(rarity))) {
            return Optional.empty();
        }
        final Optional<AugmentCrystalItem> rolled = roll(rarity, random);
        if (rolled.isEmpty()) {
            UtilMessage.message(player, PREFIX, "champions.augment.unidentified.empty");
            return Optional.empty();
        }

        final AugmentCrystalItem crystal = rolled.get();
        // Use the item up first, so a crystal identified from the last of a stack can take its slot
        if (held.getAmount() > 1) {
            held.setAmount(held.getAmount() - 1);
            player.getInventory().setItemInMainHand(held);
        } else {
            player.getInventory().setItemInMainHand(null);
        }
        UtilItem.insert(player, itemFactory.create(crystal).createItemStack());
        UtilMessage.message(player, PREFIX, "champions.augment.unidentified.identified",
                crystal.getTier().getDisplayName().color(crystal.getTier().getRarity().getColor()));
        return rolled;
    }
}
