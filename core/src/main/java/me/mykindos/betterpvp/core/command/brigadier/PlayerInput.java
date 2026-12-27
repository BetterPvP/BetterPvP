package me.mykindos.betterpvp.core.command.brigadier;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.arguments.ArgumentException;
import org.bukkit.entity.Player;

/**
 * {@link CommandInput} of a command that a player executes.
 */
public class PlayerInput extends CommandInput {

    private final ClientManager clientManager;
    private final Player player;

    /**
     * @throws CommandSyntaxException if the executor is not a player
     */
    public PlayerInput(CommandContext<CommandSourceStack> context, ClientManager clientManager) throws CommandSyntaxException {
        super(context);
        if (!(context.getSource().getExecutor() instanceof final Player executor)) {
            throw ArgumentException.PLAYER_ONLY.create();
        }
        this.clientManager = clientManager;
        this.player = executor;
    }

    public Player player() {
        return player;
    }

    public Client client() {
        return clientManager.search().online(player);
    }
}
