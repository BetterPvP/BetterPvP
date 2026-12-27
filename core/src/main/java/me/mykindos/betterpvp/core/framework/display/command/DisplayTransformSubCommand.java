package me.mykindos.betterpvp.core.framework.display.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierSubCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;

/**
 * {@code /display transform} groups {@code rotate}, {@code scale} and {@code translate}.
 */
@Singleton
@BrigadierSubCommand(DisplayCommand.class)
public class DisplayTransformSubCommand extends BrigadierCommand {

    @Inject
    public DisplayTransformSubCommand(ClientManager clientManager) {
        super(clientManager, "transform", "core.command.display-transform.description");
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.display", "core.display.transform.usage"));
    }
}
