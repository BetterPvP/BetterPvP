package me.mykindos.betterpvp.core.command.commands.admin.zone;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import me.mykindos.betterpvp.core.world.zone.discovery.ZoneDiscoveryService;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

/**
 * {@code /zone discovery remove <player> <zoneKey>} removes one discovery, so re-entering the zone notifies again.
 */
@Singleton
@BrigadierSubCommand(ZoneDiscoverySubCommand.class)
public class ZoneDiscoveryRemoveSubCommand extends AbstractZoneDiscoverySubCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<Key> zone = zoneArgument();

    @Inject
    public ZoneDiscoveryRemoveSubCommand(ClientManager clientManager, ZoneDiscoveryService discoveryService, ZoneManager zoneManager, Core core) {
        super(clientManager, "remove", "core.command.zone.discovery.remove.description", discoveryService, zoneManager, core);
        anySender(this::run, target, zone);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        zone(sender, input.get(this.zone)).ifPresent(zone ->
                withPlayer(sender, input.get(this.target), target ->
                        discoveryService.remove(target, zone).thenRun(() -> UtilServer.runTask(core, () ->
                                UtilMessage.message(sender, "core.prefix.zones", "core.command.zone.discovery.removed",
                                        Component.text(zone.getKey().asString(), NamedTextColor.WHITE),
                                        Component.text(target.getName(), NamedTextColor.YELLOW))))));
    }
}
