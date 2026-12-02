package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.flameguard;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:flameguard_rune")
public class FlameguardRuneItem extends RuneItem {

    @Inject
    FlameguardRuneItem(FlameguardRune rune) {
        super(rune, RuneColor.ARMOR, ItemRarity.UNCOMMON);
    }
}
