package me.mykindos.betterpvp.core.command.commands.admin.zone;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryService;
import org.bukkit.entity.Player;

/**
 * {@code /zone discovery remove <player> <zoneKey>} — removes a single discovery so re-entering the zone re-triggers
 * the notification.
 */
@Singleton
public class ZoneDiscoveryRemoveSubCommand extends AbstractZoneDiscoverySubCommand {

    @Inject
    ZoneDiscoveryRemoveSubCommand(ClientManager clientManager, ZoneDiscoveryService discoveryService,
                                  ZoneManager zoneManager, Core core) {
        super(clientManager, discoveryService, zoneManager, core);
    }

    @Override
    public String getName() {
        return "remove";
    }

    @Override
    public String getDescription() {
        return "core.command.zone.discovery.remove.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        final String[] stripped = stripName(args);
        if (stripped.length < 2) {
            ZoneCommand.usage(player, "/zone discovery remove <player> <zoneKey>");
            return;
        }

        final String targetName = stripped[0];
        final Zone zone = resolveZone(stripped[1]);
        if (zone == null) {
            ZoneCommand.error(player, "core.command.zone.unknown_zone", stripped[1]);
            return;
        }

        clientManager.search(player).offline(targetName).thenAccept(result -> {
            if (result.isEmpty()) {
                UtilServer.runTask(core, () -> ZoneCommand.error(player, "core.command.zone.player_not_found", targetName));
                return;
            }
            final Client target = result.get();
            discoveryService.remove(target, zone).thenRun(() -> UtilServer.runTask(core, () ->
                    success(player, "core.command.zone.discovery.remove.success", zone, target)));
        });
    }

    @Override
    public String getArgumentType(int argCount) {
        if (argCount == 1) {
            return ArgumentType.PLAYER.name();
        }
        if (argCount == 2) {
            return zoneArgType();
        }
        return ArgumentType.NONE.name();
    }
}
