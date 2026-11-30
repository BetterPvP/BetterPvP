package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.framework.agones.AgonesLifecycle;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import me.mykindos.betterpvp.core.item.impl.ability.EndlessQuiverAbility;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;

/**
 * The core services Guice builds, which {@link CoreComponent} takes from here.
 */
public interface GuiceOwnedServices {

    AgonesLifecycle agonesLifecycle();

    CannonService cannonService();

    EndlessQuiverAbility endlessQuiverAbility();

    SocketableRegistry socketableRegistry();

}
