package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.List;

/**
 * Plain swords, axes and the bow.
 */
public final class WeaponsFeature extends BaseFeature {

    @Inject
    WeaponsFeature(Bow bow,
            CrudeSword crudeSword,
            CrudeAxe crudeAxe,
            RusticSword rusticSword,
            RusticAxe rusticAxe,
            StandardSword standardSword,
            StandardAxe standardAxe,
            PowerSword powerSword,
            PowerAxe powerAxe,
            BoosterSword boosterSword,
            BoosterAxe boosterAxe,
            AncientSword ancientSword,
            AncientAxe ancientAxe) {
        List<BaseItem> items = List.of(crudeSword, crudeAxe, rusticSword, rusticAxe, standardSword, standardAxe,
                powerSword, powerAxe, boosterSword, boosterAxe, ancientSword, ancientAxe, bow);
        listen(bow);
        reloadAny(items);
        provide().items(items);
    }

}
