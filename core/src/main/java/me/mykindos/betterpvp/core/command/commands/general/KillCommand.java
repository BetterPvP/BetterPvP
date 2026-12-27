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
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.events.kill.PlayerSuicideEvent;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Kills the executor, unless they are frozen. An admin can name another player to kill them instead.
 */
@Singleton
public class KillCommand extends BrigadierCommand {

    private final CommandArgument<String> target = CommandArgument.of("player", BPvPArgumentTypes::playerName)
            .requires(source -> senderHasRank(source, Rank.ADMIN));

    private final EffectManager effectManager;

    @Inject
    public KillCommand(ClientManager clientManager, EffectManager effectManager) {
        super(clientManager, "kill", "core.command.kill.description");
        this.effectManager = effectManager;
        playerOnly(this::killSelf);
        anySender(this::killTarget, target);
    }

    private void killSelf(PlayerInput input) {
        final Player player = input.player();
        if (effectManager.hasEffect(player, EffectTypes.FROZEN)) {
            UtilMessage.message(player, "core.prefix.command", "core.command.kill.self.blocked");
            return;
        }
        UtilServer.callEvent(new PlayerSuicideEvent(player, () -> {
            player.setHealth(0);
            UtilMessage.message(player, "core.prefix.command", "core.command.kill.self.success");
        }));
    }

    private void killTarget(CommandInput input) {
        final Player target = Bukkit.getPlayer(input.get(this.target));
        if (target != null) {
            target.setHealth(0);
            UtilMessage.message(input.sender(), "core.prefix.command", "core.command.kill.other.success",
                    Component.text(target.getName(), NamedTextColor.YELLOW));
        }
    }
}
