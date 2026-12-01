package me.mykindos.betterpvp.core.chat.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import org.bukkit.entity.Player;

@Singleton
public class ChannelCommand extends Command {

    @Inject
    ChannelCommand() {
    }
    @Override
    public String getName() {
        return "channel";
    }

    @Override
    public String getDescription() {
        return "core.command.channel.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {

    }
}
