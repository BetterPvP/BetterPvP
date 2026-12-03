package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.vampirism;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@ItemKey("core:vampirism_rune")
@EqualsAndHashCode(callSuper = false)
public class VampirismRuneItem extends RuneItem {

    @Inject
    VampirismRuneItem(VampirismRune rune) {
        super(rune, RuneColor.WEAPON, ItemRarity.LEGENDARY);
    }
}
