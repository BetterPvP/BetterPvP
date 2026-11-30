package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.ferocity;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:ferocity_rune")
public class FerocityRuneItem extends RuneItem {

    @Inject
    FerocityRuneItem(FerocityRune rune) {
        super(rune, RuneColor.WEAPON, ItemRarity.RARE);
    }
}
