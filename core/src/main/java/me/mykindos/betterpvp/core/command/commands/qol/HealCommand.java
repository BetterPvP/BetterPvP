package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.command.brigadier.arguments.BPvPArgumentTypes;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Heals the executor, or a named online player, to full health.
 */
@Singleton
public class HealCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName);

    @Inject
    public HealCommand(ClientManager clientManager) {
        super(clientManager, "heal", "core.command.heal.description");
        playerOnly(this::healSelf);
        anySender(this::healTarget, target);
    }

    private void healSelf(PlayerInput input) {
        final Player player = input.player();
        player.setHealth(UtilPlayer.getMaxHealth(player));
        UtilMessage.message(player, "core.prefix.heal", "core.command.heal.self.success");
    }

    private void healTarget(CommandInput input) {
        final Player target = Bukkit.getPlayer(input.get(this.target));
        if (target != null) {
            target.setHealth(UtilPlayer.getMaxHealth(target));
            UtilMessage.message(input.sender(), "core.prefix.heal", "core.command.heal.other.success",
                    Component.text(target.getName()));
        }
    }
}
