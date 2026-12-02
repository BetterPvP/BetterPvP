package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Plain swords, axes and the bow.
 */
public final class WeaponsFeature implements Feature {

    private final List<Listener> listeners;
    private final List<BaseItem> items;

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
        this.listeners = List.of(bow);
        this.items = List.of(crudeSword, crudeAxe, rusticSword, rusticAxe, standardSword, standardAxe, powerSword,
                powerAxe, boosterSword, boosterAxe, ancientSword, ancientAxe, bow);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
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
