package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.greed;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@ItemKey("core:greed_rune")
@EqualsAndHashCode(callSuper = false)
public class GreedRuneItem extends RuneItem {

    @Inject
    GreedRuneItem(GreedRune rune) {
        super(rune, RuneColor.WEAPON, ItemRarity.RARE);
    }
}
