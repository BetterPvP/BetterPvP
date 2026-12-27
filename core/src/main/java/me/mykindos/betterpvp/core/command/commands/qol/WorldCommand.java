package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacks;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.menu.GuiWorldManager;

/**
 * Opens the world manager menu.
 */
@Singleton
public class WorldCommand extends BrigadierCommand {

    private final WorldHandler worldHandler;
    private final ChatCallbacks callbacks;

    @Inject
    public WorldCommand(ClientManager clientManager, WorldHandler worldHandler, ChatCallbacks callbacks) {
        super(clientManager, "world", "core.command.world.description");
        this.worldHandler = worldHandler;
        this.callbacks = callbacks;
        playerOnly(input -> new GuiWorldManager(worldHandler, callbacks, null).show(input.player()));
    }
}
