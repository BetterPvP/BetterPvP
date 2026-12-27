package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.command.CommandSender;

/**
 * Display entity editing tools: {@code summon}, {@code select}, {@code deselect}, {@code remove}, {@code transform} and {@code interpolation}.
 */
@Singleton
public class DisplayCommand extends BrigadierCommand {

    @Inject
    public DisplayCommand(ClientManager clientManager) {
        super(clientManager, "display", "core.command.display.description");
        anySender(this::run);
    }

    private void run(CommandInput input) {
        final CommandSender sender = input.sender();
        UtilMessage.message(sender, "core.prefix.display", "core.display.help.header");
        UtilMessage.message(sender, "core.prefix.display", "core.display.help.summon");
        UtilMessage.message(sender, "core.prefix.display", "core.display.help.select");
        UtilMessage.message(sender, "core.prefix.display", "core.display.help.deselect");
        UtilMessage.message(sender, "core.prefix.display", "core.display.help.remove");
        UtilMessage.message(sender, "core.prefix.display", "core.display.help.transform");
    }
}
