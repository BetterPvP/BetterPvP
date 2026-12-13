package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.essence;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:essence_rune")
public class EssenceRuneItem extends RuneItem {

    @Inject
    EssenceRuneItem(EssenceRune rune) {
        super(rune, RuneColor.WEAPON, ItemRarity.UNCOMMON);
    }
}
