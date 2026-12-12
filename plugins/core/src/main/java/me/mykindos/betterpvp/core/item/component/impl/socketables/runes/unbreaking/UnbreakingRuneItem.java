package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.unbreaking;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.item.ItemKey;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneColor;
import me.mykindos.betterpvp.core.item.component.impl.socketables.runes.RuneItem;

@Singleton
@EqualsAndHashCode(callSuper = false)
@ItemKey("core:unbreaking_rune")
public class UnbreakingRuneItem extends RuneItem {

    @Inject
    UnbreakingRuneItem(UnbreakingRune rune) {
        super(rune, RuneColor.MISC, ItemRarity.MYTHICAL);
    }
}
