package me.mykindos.betterpvp.core.command.commands.admin.zone;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryRecord;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * {@code /zone discovery list <player>} — prints the zones a player has discovered, with timestamps.
 */
@Singleton
public class ZoneDiscoveryListSubCommand extends AbstractZoneDiscoverySubCommand {

    @Inject
    ZoneDiscoveryListSubCommand(ClientManager clientManager, ZoneDiscoveryService discoveryService,
                                ZoneManager zoneManager, Core core) {
        super(clientManager, discoveryService, zoneManager, core);
    }

    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    public String getName() {
        return "list";
    }

    @Override
    public String getDescription() {
        return "core.command.zone.discovery.list.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        final String[] stripped = stripName(args);
        if (stripped.length < 1) {
            ZoneCommand.usage(player, "/zone discovery list <player>");
            return;
        }

        final String targetName = stripped[0];
        clientManager.search(player).offline(targetName).thenAccept(result -> {
            if (result.isEmpty()) {
                UtilServer.runTask(core, () -> ZoneCommand.error(player, "core.command.zone.player_not_found", targetName));
                return;
            }
            final Client target = result.get();
            discoveryService.list(target).thenAccept(records ->
                    UtilServer.runTask(core, () -> printDiscoveries(player, target, records)));
        });
    }

    private void printDiscoveries(Player player, Client target, List<ZoneDiscoveryRecord> records) {
        final Component name = Component.text(target.getName(), NamedTextColor.YELLOW);
        if (records.isEmpty()) {
            UtilMessage.message(player, ZoneCommand.PREFIX, "core.command.zone.discovery.list.none", name);
            return;
        }
        UtilMessage.message(player, ZoneCommand.PREFIX, "core.command.zone.discovery.list.header",
                name, Component.text(records.size(), NamedTextColor.YELLOW));
        for (ZoneDiscoveryRecord record : records) {
            UtilMessage.message(player, ZoneCommand.PREFIX, Component.text("  ")
                    .append(Component.text(record.getDisplayName(), NamedTextColor.WHITE))
                    .append(Component.text(" (" + record.getZoneKey() + ") ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(TIMESTAMP_FORMAT.format(record.getDiscoveredAt()), NamedTextColor.GRAY)));
        }
    }

    @Override
    public String getArgumentType(int argCount) {
        return argCount == 1 ? ArgumentType.PLAYER.name() : ArgumentType.NONE.name();
    }
}
