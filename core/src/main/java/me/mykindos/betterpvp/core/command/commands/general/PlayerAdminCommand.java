package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.server.CrossServerMessageService;
import me.mykindos.betterpvp.core.framework.server.ServerMessage;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.entity.Player;

/**
 * Sends a message to staff on every server. A muted player can still use it, at most once every two minutes.
 */
@Singleton
public class PlayerAdminCommand extends BrigadierCommand {

    private final CommandArgument<String> message = CommandArgument.of("message", StringArgumentType::greedyString);

    private final CooldownManager cooldownManager;
    private final CrossServerMessageService crossServerMessageService;

    @Inject
    public PlayerAdminCommand(ClientManager clientManager, CooldownManager cooldownManager, CrossServerMessageService crossServerMessageService) {
        super(clientManager, "admin", "core.command.player-admin.description");
        this.cooldownManager = cooldownManager;
        this.crossServerMessageService = crossServerMessageService;
        getAliases().add("a");
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.core", "core.command.admin.message_required"));
        playerOnly(this::send, message);
    }

    private void send(PlayerInput input) {
        final Player player = input.player();
        final Client client = input.client();
        if (client.hasPunishment(PunishmentTypes.MUTE) && !cooldownManager.use(player, getName(), 120, false, false)) {
            UtilMessage.message(player, "core.prefix.core", "core.command.admin.cooldown");
            return;
        }
        crossServerMessageService.broadcast(ServerMessage.builder()
                .channel("AdminMessage")
                .message(input.get(message))
                .metadata("sender", player.getUniqueId().toString())
                .build());
        new SoundEffect("minecraft", "block.amethyst_block.resonate", 1.0F).play(player);
    }
}
