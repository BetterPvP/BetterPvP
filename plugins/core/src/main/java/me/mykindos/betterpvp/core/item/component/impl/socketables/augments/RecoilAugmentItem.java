package me.mykindos.betterpvp.core.item.component.impl.socketables.augments;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

/** Spike (CLANS-225): the crystal for {@link RecoilAugment}. Uses the rune model until augments get their own. */
@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:recoil_augment")
public class RecoilAugmentItem extends RuneItem {

    @Inject
    RecoilAugmentItem(RecoilAugment augment) {
        super(augment, RuneColor.MISC, ItemRarity.LEGENDARY);
    }
}
