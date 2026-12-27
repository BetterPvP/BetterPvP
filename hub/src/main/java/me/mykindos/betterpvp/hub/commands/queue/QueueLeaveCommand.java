package me.mykindos.betterpvp.hub.commands.queue;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.hub.feature.queue.HubQueueStatusRegistry;
import me.mykindos.betterpvp.orchestration.api.OrchestrationGateway;
import org.bukkit.entity.Player;

/**
 * {@code /queue leave} takes the executor out of the queue they are in.
 */
@Singleton
@BrigadierSubCommand(QueueCommand.class)
public class QueueLeaveCommand extends BrigadierCommand {

    private final OrchestrationGateway orchestrationGateway;
    private final HubQueueStatusRegistry queueStatusRegistry;

    @Inject
    public QueueLeaveCommand(ClientManager clientManager, OrchestrationGateway orchestrationGateway, HubQueueStatusRegistry queueStatusRegistry) {
        super(clientManager, "leave", "hub.command.queue-leave.description");
        this.orchestrationGateway = orchestrationGateway;
        this.queueStatusRegistry = queueStatusRegistry;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        if (queueStatusRegistry.getStatus(player.getUniqueId()).isEmpty()) {
            UtilMessage.message(player, "core.prefix.queue", "hub.queue.not-queued-any");
            return;
        }
        try {
            orchestrationGateway.leaveQueue(player.getUniqueId()).join();
            UtilMessage.message(player, "core.prefix.queue", "hub.queue.leave.success");
        } catch (Exception ex) {
            QueueCommandSupport.logCommandFailure("leave queue for " + player.getName(), ex);
            UtilMessage.message(player, "core.prefix.queue", "hub.queue.leave.failed");
        }
    }
}
