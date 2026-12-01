package me.mykindos.betterpvp.core.item.component.impl.access;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.access.AccessScope;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.item.ItemRegistry;

import java.util.Set;

/**
 * Builds {@link RestrictedAccessComponent}s. An item that gates some of its uses injects this and adds the component it
 * returns.
 */
@Singleton
public class RestrictedAccess {

    private final ItemAccessService accessService;
    private final ItemRegistry itemRegistry;

    @Inject
    RestrictedAccess(ItemAccessService accessService, ItemRegistry itemRegistry) {
        this.accessService = accessService;
        this.itemRegistry = itemRegistry;
    }

    /** A component that enforces {@code scopes} and lists the requirements behind them in the item's lore. */
    public RestrictedAccessComponent component(Set<AccessScope> scopes) {
        return new RestrictedAccessComponent(scopes, accessService, itemRegistry);
    }
}
