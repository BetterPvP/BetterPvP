package me.mykindos.betterpvp.buildserver;

import lombok.experimental.UtilityClass;
import org.bukkit.entity.Player;

/**
 * Who may build. The proxies let someone without the permission in only when an administrator sent them, so anyone here
 * without it is a visitor.
 */
@UtilityClass
class Builders {

    static final String PERMISSION = "betterpvp.build.join";

    static boolean isBuilder(Player player) {
        return player.hasPermission(PERMISSION);
    }
}
