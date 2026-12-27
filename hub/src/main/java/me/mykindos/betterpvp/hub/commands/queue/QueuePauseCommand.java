package me.mykindos.betterpvp.hub.commands.queue;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.orchestration.api.OrchestrationGateway;
import me.mykindos.betterpvp.orchestration.model.QueueState;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

/**
 * {@code /queue pause <server>} stops a server admitting players from its queue.
 */
@Singleton
@BrigadierSubCommand(QueueCommand.class)
public class QueuePauseCommand extends BrigadierCommand {

    private final CommandArgument<String> server = CommandArgument.of("server", StringArgumentType::word);

    private final OrchestrationGateway orchestrationGateway;

    @Inject
    public QueuePauseCommand(ClientManager clientManager, OrchestrationGateway orchestrationGateway) {
        super(clientManager, "pause", "hub.command.queue-pause.description");
        this.orchestrationGateway = orchestrationGateway;
        anySender(input -> setState(input.sender(), input.get(server)), server);
    }

    private void setState(CommandSender sender, String serverName) {
        try {
            orchestrationGateway.setQueueState(QueueCommandSupport.buildTarget(serverName), QueueState.PAUSED).join();
            UtilMessage.message(sender, "core.prefix.queue", "hub.queue.state-set",
                    Component.text(serverName, NamedTextColor.YELLOW),
                    Component.text(QueueState.PAUSED.name(), NamedTextColor.YELLOW));
        } catch (Exception ex) {
            QueueCommandSupport.logCommandFailure("update queue state for " + serverName + " to PAUSED", ex);
            UtilMessage.message(sender, "core.prefix.queue", "hub.queue.state-set.failed");
        }
    }
}
