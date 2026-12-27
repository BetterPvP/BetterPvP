package me.mykindos.betterpvp.core.command.commands.general;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.time.Duration;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.gamer.properties.GamerProperty;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Shows the executor's total time played, and this season's when Clans is running.
 */
@Singleton
public class PlayTimeCommand extends BrigadierCommand {

    @Inject
    public PlayTimeCommand(ClientManager clientManager) {
        super(clientManager, "playtime", "core.command.play-time.description");
        getAliases().add("timeplayed");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Client client = input.client();
        final String total = UtilTime.humanReadableFormat(Duration.ofMillis((Long) client.getProperty(ClientProperty.TIME_PLAYED).orElse(0L)));
        UtilMessage.message(player, "core.prefix.command", "core.command.playtime.total", total);
        if (Bukkit.getPluginManager().getPlugin("Clans") != null) {
            final String season = UtilTime.humanReadableFormat(Duration.ofMillis((Long) client.getGamer().getProperty(GamerProperty.TIME_PLAYED).orElse(0L)));
            UtilMessage.message(player, "core.prefix.command", "core.command.playtime.season", season);
        }
    }
}
