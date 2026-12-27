package me.mykindos.betterpvp.core.command.commands.qol;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.util.List;
import java.util.Map;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.GameMode;

/**
 * Sets the executor's game mode by name, letter or number.
 */
@Singleton
public class GamemodeCommand extends BrigadierCommand {

    private static final Map<GameMode, List<String>> NAMES = Map.of(
            GameMode.SURVIVAL, List.of("survival", "s", "0"),
            GameMode.CREATIVE, List.of("creative", "c", "1"),
            GameMode.ADVENTURE, List.of("adventure", "a", "2"),
            GameMode.SPECTATOR, List.of("spectator", "sp", "3"));

    @Inject
    public GamemodeCommand(ClientManager clientManager) {
        super(clientManager, "gamemode", "core.command.gamemode.description");
        getAliases().add("gm");
        anySender(input -> UtilMessage.message(input.sender(), "core.prefix.command", "core.command.gamemode.invalid"));
        NAMES.forEach((mode, names) -> names.forEach(name ->
                playerOnly(input -> input.player().setGameMode(mode), literal(name))));
    }
}
