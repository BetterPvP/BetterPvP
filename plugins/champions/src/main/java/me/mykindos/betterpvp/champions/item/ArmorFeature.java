package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.framework.feature.FeatureContent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;

import java.util.Collection;
import java.util.Set;

/**
 * Role armour, plain and reinforced: the items {@link ArmorModule} binds.
 */
public final class ArmorFeature implements Feature {

    private final Set<BaseItem> items;

    @Inject
    ArmorFeature(@RoleArmor Set<BaseItem> items) {
        this.items = items;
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
