package me.mykindos.betterpvp.core.combat.combatlog.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.combatlog.events.PlayerCombatLogEvent;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * Tells the executor whether logging out now would leave a combat log behind.
 */
@Singleton
public class LogoutCommand extends BrigadierCommand {

    @Inject
    public LogoutCommand(ClientManager clientManager) {
        super(clientManager, "logout", "core.command.logout.description");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final PlayerCombatLogEvent event = UtilServer.callEvent(new PlayerCombatLogEvent(input.client(), player));
        UtilMessage.message(player, "core.prefix.logout", "core.command.logout.status",
                Translations.component(event.isSafe() ? "core.command.logout.safe" : "core.command.logout.unsafe")
                        .color(event.isSafe() ? NamedTextColor.GREEN : NamedTextColor.RED));
    }
}
