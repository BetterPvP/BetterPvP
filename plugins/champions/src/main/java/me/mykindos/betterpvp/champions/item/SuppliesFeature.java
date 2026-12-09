package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.List;

/**
 * Food, potions, throwing webs and the booster pickaxe.
 */
public final class SuppliesFeature extends BaseFeature {

    @Inject
    SuppliesFeature(BoosterPickaxe boosterPickaxe,
            EnergyApple energyApple,
            EnergyElixir energyElixir,
            MushroomStew mushroomStew,
            PurificationPotion purificationPotion,
            RabbitStew rabbitStew,
            SuspiciousStew suspiciousStew,
            ThrowingWeb throwingWeb) {
        List<BaseItem> items = List.of(boosterPickaxe, energyApple, energyElixir, mushroomStew, purificationPotion,
                rabbitStew, suspiciousStew, throwingWeb);
        reloadAny(items);
        provide().items(items);
    }

}
