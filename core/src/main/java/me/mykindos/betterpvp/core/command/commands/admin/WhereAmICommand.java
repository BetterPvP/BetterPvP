package me.mykindos.betterpvp.core.command.commands.admin;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.framework.net.ServerLabel;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public class WhereAmICommand extends Command implements IConsoleCommand {

    private final ServerLabel serverLabel;
    private final RoleGate roleGate;

    @Inject
    public WhereAmICommand(ServerLabel serverLabel, RoleGate roleGate) {
        this.serverLabel = serverLabel;
        this.roleGate = roleGate;
    }

    @Override
    public String getName() {
        return "whereami";
    }

    @Override
    public String getDescription() {
        return "core.command.whereami.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        execute(player, args);
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        UtilMessage.message(sender, "core.prefix.command", "core.command.whereami.message",
                Component.text(serverLabel.get(), NamedTextColor.GREEN),
                Component.text(Core.getCurrentRealm().getServer().getName(), NamedTextColor.YELLOW),
                Component.text(roleGate.getRole().getId(), NamedTextColor.YELLOW));
    }

    @Override
    public Rank getRequiredRank() {
        return Rank.HELPER;
    }
}
