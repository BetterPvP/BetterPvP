package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.detonation;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:detonation_rune")
public class DetonationRuneItem extends RuneItem {

    @Inject
    DetonationRuneItem(DetonationRune rune) {
        super(rune, RuneColor.WEAPON, ItemRarity.EPIC);
    }
}
