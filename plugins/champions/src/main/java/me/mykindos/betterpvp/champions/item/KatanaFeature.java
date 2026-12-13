package me.mykindos.betterpvp.champions.item;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.feature.BaseFeature;
import me.mykindos.betterpvp.core.item.BaseItem;

import java.util.List;

/**
 * The Hinokami katana, which needs ModelEngine for its model.
 */
@PluginAdapter("ModelEngine")
public final class KatanaFeature extends BaseFeature {

    @Inject
    KatanaFeature(KatanaHinokami katanaHinokami) {
        List<BaseItem> items = List.of(katanaHinokami);
        reloadAny(items);
        provide().items(items);
    }

}
