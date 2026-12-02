package me.mykindos.betterpvp.rolecheck;

import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * Says it runs on every role inside a package that already does, for the role spelling check to find.
 */
@RunsOn(ServerRole.ALL)
public final class RedundantlyEverywhere {
}
