package me.mykindos.betterpvp.hub.commands.queue;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.hub.feature.queue.HubQueueStatusRegistry;
import me.mykindos.betterpvp.orchestration.model.QueueStatusUpdate;
import org.bukkit.entity.Player;

/**
 * Shows the executor's place in the queue they are in. Its subcommands leave the queue and manage server queues.
 */
@Singleton
public class QueueCommand extends BrigadierCommand {

    private final HubQueueStatusRegistry queueStatusRegistry;

    @Inject
    public QueueCommand(ClientManager clientManager, HubQueueStatusRegistry queueStatusRegistry) {
        super(clientManager, "queue", "hub.command.queue.description");
        this.queueStatusRegistry = queueStatusRegistry;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final QueueStatusUpdate status = queueStatusRegistry.getStatus(player.getUniqueId()).orElse(null);
        if (status == null) {
            UtilMessage.message(player, "core.prefix.queue", "hub.queue.not-queued-any");
            return;
        }
        UtilMessage.message(player, "core.prefix.queue", "hub.queue.status-header");
        UtilMessage.message(player, QueueCommandSupport.buildQueueMessage(status));
    }
}
