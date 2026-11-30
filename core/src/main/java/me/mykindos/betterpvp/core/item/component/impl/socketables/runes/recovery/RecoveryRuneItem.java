package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.recovery;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:recovery_rune")
public class RecoveryRuneItem extends RuneItem {

    @Inject
    RecoveryRuneItem(RecoveryRune rune) {
        super(rune, RuneColor.ARMOR, ItemRarity.EPIC);
    }
}
