package me.mykindos.betterpvp.core.client.punishments.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.punishments.PunishmentHandler;
import me.mykindos.betterpvp.core.client.punishments.menu.PunishmentMenu;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
public class PunishCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);
    private final CommandArgument<String> reason = CommandArgument.of("reason", StringArgumentType::greedyString);

    private final Core core;
    private final PunishmentHandler punishmentHandler;

    @Inject
    public PunishCommand(ClientManager clientManager, Core core, PunishmentHandler punishmentHandler) {
        super(clientManager, "punish", "core.command.punish.description");
        this.core = core;
        this.punishmentHandler = punishmentHandler;
        playerOnly(input -> execute(input.player(), input.client()));
        playerOnly(input -> execute(input.player(), input.client(),
                input.get(target), input.get(reason)), target, reason);
    }

    private void execute(Player player, Client client, String... args) {
        if (args.length < 2) {
            UtilMessage.message(player, "core.prefix.command", "core.command.punish.usage");
            return;
        }

        clientManager.search().offline(args[0]).thenAcceptAsync(clientOptional -> {
            if (clientOptional.isEmpty()) {
                UtilMessage.message(player, "core.prefix.command", "core.command.punish.client.not_found",
                        Component.text(args[0], NamedTextColor.YELLOW));
                return;
            }
            Client target = clientOptional.get();
            if (target.getRank().getId() >= client.getRank().getId()) {
                UtilMessage.message(player, "core.prefix.command", "core.command.punish.rank.too_high");
                return;
            }

            PunishmentMenu punishmentMenu = new PunishmentMenu(client,
                    target,
                    String.join(" ", Arrays.copyOfRange(args, 1, args.length)),
                    punishmentHandler,
                    null);
            UtilServer.runTask(core, () -> punishmentMenu.show(player));
        });

    }
}
