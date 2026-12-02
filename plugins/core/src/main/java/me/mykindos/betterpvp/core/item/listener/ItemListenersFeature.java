package me.mykindos.betterpvp.core.item.listener;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.core.item.armor.ArmorListener;
import me.mykindos.betterpvp.core.item.attunement.AttunementListener;
import me.mykindos.betterpvp.core.item.component.impl.durability.DurabilityComponentHandler;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityAssignmentBuilder;
import me.mykindos.betterpvp.core.item.component.impl.stat.handler.MeleeDamageStatHandler;
import me.mykindos.betterpvp.core.item.overload.OverloadListener;
import me.mykindos.betterpvp.core.item.pagination.LorePaginationListener;
import me.mykindos.betterpvp.core.item.pagination.LoreRotationClock;
import me.mykindos.betterpvp.core.item.protection.DropProtectionController;
import me.mykindos.betterpvp.core.item.protection.DropProtectionListener;
import me.mykindos.betterpvp.core.item.reforging.ReforgingListener;
import me.mykindos.betterpvp.core.item.remapper.ItemLocaleRefreshListener;
import me.mykindos.betterpvp.core.item.temper.TemperService;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * How items behave once they exist: armour, durability, melee stats, purity, attunement, reforging, tempering,
 * overload, drop protection, merging, lore pages and their rotation, and refreshing translated item names.
 */
public final class ItemListenersFeature implements Feature {

    private final List<Listener> listeners;
    private final DropProtectionController dropProtection;
    private final LoreRotationClock loreRotation;

    @Inject
    ItemListenersFeature(ArmorListener armor, AttunementListener attunement, DurabilityComponentHandler durability,
                         DropProtectionController dropProtection, DropProtectionListener dropProtectionListener,
                         ItemBehaviorListener behavior, ItemLocaleRefreshListener localeRefresh,
                         LorePaginationListener lorePages, LoreRotationClock loreRotation,
                         MeleeDamageStatHandler meleeDamage, OverloadListener overload, PurityAssignmentBuilder purity,
                         ReforgingListener reforging, TemperService temper) {
        // Purity assignment adds its item builder when built, so taking it is all it needs
        this.listeners = List.of(armor, attunement, durability, dropProtectionListener, behavior, localeRefresh,
                lorePages, meleeDamage, overload, reforging, temper);
        this.loreRotation = loreRotation;
        this.dropProtection = dropProtection;
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    /** Drop protection reads its drop count and expiry from core's settings. */
    @Override
    public Collection<Reloadable> reloadables() {
        return List.of(dropProtection);
    }

    @Override
    public Collection<Object> tickers() {
        return List.of(loreRotation);
    }
}
