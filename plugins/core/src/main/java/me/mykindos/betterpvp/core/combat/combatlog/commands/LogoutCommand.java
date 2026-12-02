package me.mykindos.betterpvp.core.combat.combatlog.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.combat.combatlog.events.PlayerCombatLogEvent;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

@Singleton
public class LogoutCommand extends Command {

    @Inject
    LogoutCommand() {
    }

    @Override
    public String getName() {
        return "logout";
    }

    @Override
    public String getDescription() {
        return "core.command.logout.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        PlayerCombatLogEvent event = UtilServer.callEvent(new PlayerCombatLogEvent(client, player));
        String result = event.isSafe() ? "safe" : "unsafe";
        UtilMessage.message(player, "core.prefix.logout", "core.command.logout.status",
                Translations.component("core.command.logout." + result)
                        .color(event.isSafe() ? NamedTextColor.GREEN : NamedTextColor.RED));
    }
}
