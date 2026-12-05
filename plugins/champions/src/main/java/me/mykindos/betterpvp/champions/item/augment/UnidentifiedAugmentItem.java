package me.mykindos.betterpvp.champions.item.augment;

import lombok.Getter;
import me.mykindos.betterpvp.core.interaction.component.InteractionContainerComponent;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.DescriptionComponent;
import me.mykindos.betterpvp.core.item.component.impl.duplication.NotDuplicableComponent;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * An unidentified augment of one rarity (CLANS-302), named "Augment: ???" in that rarity's colour. Right clicking it
 * turns it into a random Augment Crystal of the same rarity ({@link UnidentifiedAugments#identify}). Drop tables list
 * these, one per rarity, instead of every crystal.
 * <p>
 * Like a crystal, the Mirror of Kalandra can't duplicate it.
 */
@Getter
public final class UnidentifiedAugmentItem extends BaseItem {

    private final @NotNull ItemRarity rarity;

    UnidentifiedAugmentItem(@NotNull ItemRarity rarity, @NotNull UnidentifiedAugments augments) {
        super(translatableName("champions.item.unidentified-augment.name"), ItemStack.of(Material.ECHO_SHARD),
                ItemGroup.MATERIAL, rarity);
        this.rarity = rarity;
        addBaseComponent(DescriptionComponent.translatable(1, "champions.item.unidentified-augment.lore"));
        addBaseComponent(NotDuplicableComponent.INSTANCE);
        addBaseComponent(InteractionContainerComponent.builder()
                .root(InteractionInputs.RIGHT_CLICK, new IdentifyAugmentInteraction(rarity, augments))
                .build());
    }

    @Override
    public String toString() {
        return "UnidentifiedAugmentItem[" + rarity + "]";
    }
}
