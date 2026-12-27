package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Collection;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.framework.server.CrossServerMessageService;
import me.mykindos.betterpvp.core.framework.server.ServerMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.entity.Player;

/**
 * Sends a staff message to a player anywhere on the network. A name that matches no one online here is looked up
 * across the network before it counts as no match.
 */
@Singleton
public class AdminMessageCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<String> message = CommandArgument.of("message", StringArgumentType::greedyString);

    private final Core core;
    private final CrossServerMessageService crossServerMessageService;

    @Inject
    public AdminMessageCommand(ClientManager clientManager, Core core, CrossServerMessageService crossServerMessageService) {
        super(clientManager, "messageadmin", "core.command.admin-message.description");
        this.core = core;
        this.crossServerMessageService = crossServerMessageService;
        getAliases().add("ma");
        playerOnly(this::run, target, message);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Gamer gamer = input.client().getGamer();
        final String targetName = input.get(this.target);
        final String message = input.get(this.message);
        final var search = clientManager.search(player);

        // Handles zero matches
        final Collection<Client> matches = search.inform(false).advancedOnline(targetName);
        if (matches.size() > 1) {
            search.tooManyMatches(matches, targetName);
            return;
        }
        if (matches.size() == 1) {
            sendMessage(player, gamer, matches.iterator().next(), message);
            return;
        }

        // Not silent: an unknown name shows zero matches
        clientManager.search(player).offline(targetName).thenAccept(targetOptional -> {
            if (targetOptional.isEmpty()) {
                return;
            }
            final Client target = targetOptional.get();
            crossServerMessageService.isPlayerOnline(target.getName()).thenAccept(isOnline ->
                    UtilServer.runTask(core, () -> {
                        if (!isOnline) {
                            search.zeroMatches(targetName);
                            return;
                        }
                        sendMessage(player, gamer, target, message);
                    }));
        });
    }

    private void sendMessage(Player player, Gamer gamer, Client receiver, String message) {
        gamer.setLastAdminMessenger(receiver.getUuid());
        crossServerMessageService.broadcast(ServerMessage.builder()
                .channel("AdminDirectMessage")
                .message(message)
                .metadata("sender", player.getUniqueId().toString())
                .metadata("target", receiver.getUniqueId().toString())
                .build());
        new SoundEffect("minecraft", "block.amethyst_block.resonate", 1.0F).play(player);
    }
}
