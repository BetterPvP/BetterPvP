package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.attraction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:attraction_rune")
public class AttractionRuneItem extends RuneItem {

    @Inject
    AttractionRuneItem(AttractionRune rune) {
        super(rune, RuneColor.ARMOR, ItemRarity.RARE);
    }
}
