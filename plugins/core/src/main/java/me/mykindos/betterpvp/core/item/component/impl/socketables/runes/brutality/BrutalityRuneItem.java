package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.brutality;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:brutality_rune")
public class BrutalityRuneItem extends RuneItem {

    @Inject
    BrutalityRuneItem(BrutalityRune rune) {
        super(rune, RuneColor.WEAPON, ItemRarity.UNCOMMON);
    }
}
