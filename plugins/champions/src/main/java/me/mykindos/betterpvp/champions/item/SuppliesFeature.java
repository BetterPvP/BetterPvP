package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;

import java.util.Collection;
import java.util.List;

/**
 * Food, potions, throwing webs and the booster pickaxe.
 */
public final class SuppliesFeature implements Feature {

    private final List<BaseItem> items;

    @Inject
    SuppliesFeature(BoosterPickaxe boosterPickaxe,
            EnergyApple energyApple,
            EnergyElixir energyElixir,
            MushroomStew mushroomStew,
            PurificationPotion purificationPotion,
            RabbitStew rabbitStew,
            SuspiciousStew suspiciousStew,
            ThrowingWeb throwingWeb) {
        this.items = List.of(boosterPickaxe, energyApple, energyElixir, mushroomStew, purificationPotion, rabbitStew,
                suspiciousStew, throwingWeb);
    }

    @Override
    public Collection<Reloadable> reloadables() {
        return items.stream().filter(Reloadable.class::isInstance).map(Reloadable.class::cast).toList();
    }

    @Override
    public FeatureContent content() {
        return FeatureContent.builder()
                .items(items.toArray(BaseItem[]::new))
                .build();
    }

}
