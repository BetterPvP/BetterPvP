package me.mykindos.betterpvp.proxy.buildserver;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import me.mykindos.betterpvp.network.protocol.BuildMessages;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who may go onto the build server.
 * <p>
 * Builders have {@link #JOIN}. Anyone else needs a visit, which an administrator gives them and which lets them in
 * once. Velocity denies a permission nobody granted, so without a permission plugin nobody gets in.
 */
public class BuildAccess {

    public static final String JOIN = "betterpvp.build.join";
    public static final String SEND = "betterpvp.build.send";

    private final Set<UUID> visits = ConcurrentHashMap.newKeySet();

    public static boolean isBuildServer(RegisteredServer server) {
        return server.getServerInfo().getName().startsWith(BuildMessages.ROLE + "-");
    }

    public void allowVisit(UUID player) {
        visits.add(player);
    }

    /** Whether the player gets in now. Uses up their visit. */
    public boolean enter(Player player) {
        final boolean visiting = visits.remove(player.getUniqueId());
        return visiting || player.hasPermission(JOIN);
    }

    public void forget(UUID player) {
        visits.remove(player);
    }
}
