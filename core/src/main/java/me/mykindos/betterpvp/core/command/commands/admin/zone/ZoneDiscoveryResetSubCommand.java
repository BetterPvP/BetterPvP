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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

/**
 * {@code /zone discovery reset <player>} wipes every discovery a player has, so each discoverable zone notifies again.
 */
@Singleton
@BrigadierSubCommand(ZoneDiscoverySubCommand.class)
public class ZoneDiscoveryResetSubCommand extends AbstractZoneDiscoverySubCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    @Inject
    public ZoneDiscoveryResetSubCommand(ClientManager clientManager, ZoneDiscoveryService discoveryService, ZoneManager zoneManager, Core core) {
        super(clientManager, "reset", "core.command.zone.discovery.reset.description", discoveryService, zoneManager, core);
        anySender(this::run, target);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        withPlayer(sender, input.get(this.target), target ->
                discoveryService.reset(target).thenRun(() -> UtilServer.runTask(core, () ->
                        UtilMessage.message(sender, "core.prefix.zones", "core.command.zone.discovery.reset",
                                Component.text(target.getName(), NamedTextColor.YELLOW)))));
    }
}
