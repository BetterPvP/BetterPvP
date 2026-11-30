package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.hookmaster;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:hookmaster_rune")
public class HookmasterRuneItem extends RuneItem {

    @Inject
    HookmasterRuneItem(HookmasterRune rune) {
        super(rune, RuneColor.TOOL, ItemRarity.LEGENDARY);
    }
}
