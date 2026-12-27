package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.config.Config;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Shows the executor's ping, or another online player's when staff ask (or anyone, if config allows it).
 */
@Singleton
public class PingCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName)
            .requires(source -> !this.onlyStaffCanSeeOthers || senderHasRank(source, Rank.MODERATOR));

    @Inject
    @Config(path = "ping.onlyStaffCanSeeOthers", defaultValue = "true")
    private boolean onlyStaffCanSeeOthers;

    @Inject
    public PingCommand(ClientManager clientManager) {
        super(clientManager, "ping", "core.command.ping.description");
        playerOnly(this::showOwn);
        anySender(this::showTarget, target);
    }

    private void showOwn(PlayerInput input) {
        final Player player = input.player();
        UtilMessage.message(player, "core.prefix.command", "core.command.ping.self", formatPing(UtilPlayer.getPing(player)));
    }

    private void showTarget(CommandInput input) {
        final String targetName = input.get(target);
        clientManager.search(input.sender()).online(targetName).ifPresent(targetClient -> {
            final Player targetPlayer = targetClient.getGamer().getPlayer();
            if (targetPlayer == null) {
                return;
            }
            UtilMessage.message(input.sender(), "core.prefix.command", "core.command.ping.other",
                    Component.text(targetClient.getName(), NamedTextColor.YELLOW),
                    formatPing(UtilPlayer.getPing(targetPlayer)));
        });
    }

    private Component formatPing(final int ping) {
        NamedTextColor color = NamedTextColor.DARK_RED;
        if (ping <= 0) {
            color = NamedTextColor.WHITE;
        } else if (ping < 25) {
            color = NamedTextColor.DARK_GREEN;
        } else if (ping < 50) {
            color = NamedTextColor.GREEN;
        } else if (ping < 100) {
            color = NamedTextColor.GOLD;
        } else if (ping < 200) {
            color = NamedTextColor.YELLOW;
        } else if (ping < 300) {
            color = NamedTextColor.RED;
        }
        return Component.text(ping).color(color).append(Component.text("ms").color(NamedTextColor.GRAY));
    }
}
