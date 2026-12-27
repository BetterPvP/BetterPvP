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
import me.mykindos.betterpvp.orchestration.model.QueueSnapshot;
import org.bukkit.command.CommandSender;

/**
 * {@code /queue view <server>} shows a server's queue.
 */
@Singleton
@BrigadierSubCommand(QueueCommand.class)
public class QueueViewCommand extends BrigadierCommand {

    private final CommandArgument<String> server = CommandArgument.of("server", StringArgumentType::word);

    private final OrchestrationGateway orchestrationGateway;

    @Inject
    public QueueViewCommand(ClientManager clientManager, OrchestrationGateway orchestrationGateway) {
        super(clientManager, "view", "hub.command.queue-view.description");
        this.orchestrationGateway = orchestrationGateway;
        anySender(input -> view(input.sender(), input.get(server)), server);
    }

    private void view(CommandSender sender, String serverName) {
        try {
            final QueueSnapshot snapshot = orchestrationGateway.getQueueSnapshot(QueueCommandSupport.buildTarget(serverName)).join();
            UtilMessage.message(sender, "core.prefix.queue", "hub.queue.view.snapshot-header");
            UtilMessage.message(sender, QueueCommandSupport.buildQueueSnapshotMessage(snapshot));
        } catch (Exception ex) {
            QueueCommandSupport.logCommandFailure("load queue snapshot for " + serverName, ex);
            UtilMessage.message(sender, "core.prefix.queue", "hub.queue.view.failed");
        }
    }
}
