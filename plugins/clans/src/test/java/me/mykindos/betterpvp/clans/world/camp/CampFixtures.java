package me.mykindos.betterpvp.clans.world.camp;

import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.storage.SiteStorage;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Builds this package's injected classes for tests in other packages, so their constructors stay
 * package-private.
 */
public final class CampFixtures {

    private CampFixtures() {
    }

    /** A store on the only server, which has no host to race. */
    public static @NotNull CampStore campStore(@NotNull SiteStorage storage) {
        return new CampStore(storage, mock(SiteInstances.class), new RoleGate(ServerRole.ALL));
    }

    /** A store on one server of a network, hosting no camp. */
    public static @NotNull CampStore networkedCampStore(@NotNull SiteStorage storage) {
        return new CampStore(storage, mock(SiteInstances.class), new RoleGate(ServerRole.CAMP));
    }

    /** A store on the server hosting clan {@code clanId}'s camp. */
    public static @NotNull CampStore hostingCampStore(@NotNull SiteStorage storage, long clanId) {
        final SiteInstances instances = mock(SiteInstances.class);
        when(instances.forKey(Camps.keyFor(clanId))).thenReturn(List.of(mock(SiteInstance.class)));
        return new CampStore(storage, instances, new RoleGate(ServerRole.CAMP));
    }

}
