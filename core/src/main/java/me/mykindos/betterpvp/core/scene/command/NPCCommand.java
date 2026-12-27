package me.mykindos.betterpvp.core.scene.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.command.CommandSender;

/**
 * NPC tooling: {@code spawn}, {@code remove} and {@code list}.
 */
@Singleton
public class NPCCommand extends BrigadierCommand {

    @Inject
    public NPCCommand(ClientManager clientManager) {
        super(clientManager, "npc", "core.command.n-p-c.description");
        anySender(this::run);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        UtilMessage.message(sender, "core.prefix.command", "core.command.npc.help.title");
        UtilMessage.message(sender, "core.prefix.command", "core.command.npc.help.spawn");
        UtilMessage.message(sender, "core.prefix.command", "core.command.npc.help.remove");
        UtilMessage.message(sender, "core.prefix.command", "core.command.npc.help.list");
    }
}
