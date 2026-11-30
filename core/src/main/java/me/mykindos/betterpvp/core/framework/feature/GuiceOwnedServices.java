package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.chat.filter.IFilterService;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    EndlessQuiverAbility endlessQuiverAbility();

    IFilterService filterService();

    SocketableRegistry socketableRegistry();

}
