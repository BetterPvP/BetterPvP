package me.mykindos.betterpvp.champions.item.augment;

import lombok.Getter;
import me.mykindos.betterpvp.core.item.Item;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.component.impl.duplication.NotDuplicableComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

/**
 * The Augment Crystal of one {@link SkillAugmentTier}. Socketing it at the Imbuement Pedestal uses it up. Its rarity,
 * and so its glyph, is the tier's.
 * <p>
 * The Mirror of Kalandra can't duplicate a crystal (CLANS-221), though it still duplicates an item that has crystals
 * socketed.
 */
@Getter
public final class AugmentCrystalItem extends SocketableItem {

    private final @NotNull SkillAugmentTier tier;

    public AugmentCrystalItem(@NotNull SkillAugmentTier tier) {
        super(tier, Item.builder(Material.AMETHYST_SHARD).build(), ItemGroup.MATERIAL, tier.getRarity());
        this.tier = tier;
        addBaseComponent(NotDuplicableComponent.INSTANCE);
    }

    @Override
    public String toString() {
        return "AugmentCrystalItem[" + tier.getKey() + "]";
    }
}
