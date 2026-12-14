package me.mykindos.betterpvp.core.command.commands.qol;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacks;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.menu.GuiWorldManager;
import org.bukkit.entity.Player;

@Singleton
public class WorldCommand extends Command {

    private final Core plugin;
    private final WorldHandler worldHandler;
    private final ChatCallbacks callbacks;

    @Inject
    WorldCommand(Core plugin, WorldHandler worldHandler, ChatCallbacks callbacks) {
        this.plugin = plugin;
        this.worldHandler = worldHandler;
        this.callbacks = callbacks;
    }

    @Override
    public String getName() {
        return "world";
    }

    @Override
    public String getDescription() {
        return "core.command.world.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        new GuiWorldManager(plugin, worldHandler, callbacks, null).show(player);
    }
}
