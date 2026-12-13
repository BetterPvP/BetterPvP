package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.Set;

/**
 * Role armour, plain and reinforced: the items {@link ArmorModule} binds.
 */
public final class ArmorFeature extends BaseFeature {

    @Inject
    ArmorFeature(@RoleArmor Set<BaseItem> items) {
        reloadAny(items);
        provide().items(items);
    }

}
