package me.mykindos.betterpvp.rolecheck.narrow;

import me.mykindos.betterpvp.core.framework.role.RunsOn;
import me.mykindos.betterpvp.core.framework.role.ServerRole;

/**
 * Widens itself out of a narrower package, which is what {@code ServerRole.ALL} is for, so the check leaves it alone.
 */
@RunsOn(ServerRole.ALL)
public final class WidenedEverywhere {
}
