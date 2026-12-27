package me.mykindos.betterpvp.core.stats.command;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Optional;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandArgument;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.stats.Leaderboard;
import me.mykindos.betterpvp.core.stats.menu.LeaderboardCategoryMenu;
import me.mykindos.betterpvp.core.stats.menu.LeaderboardMenu;
import me.mykindos.betterpvp.core.stats.repository.LeaderboardManager;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * {@code /leaderboard} opens the leaderboard categories, and {@code /leaderboard <name>} opens one leaderboard.
 */
@Singleton
public class LeaderboardCommand extends BrigadierCommand {

    private final CommandArgument<String> leaderboard;

    private final LeaderboardManager leaderboards;

    @Inject
    public LeaderboardCommand(ClientManager clientManager, LeaderboardManager leaderboards) {
        super(clientManager, "leaderboard", "core.command.leaderboard.description");
        this.leaderboards = leaderboards;
        getAliases().add("lb");
        getAliases().add("top");
        this.leaderboard = CommandArgument.of("leaderboard", StringArgumentType::greedyString)
                .suggests(source -> leaderboards.getViewable().keySet().stream());
        playerOnly(input -> new LeaderboardCategoryMenu(leaderboards).show(input.player()));
        playerOnly(this::openLeaderboard, leaderboard);
    }

    private void openLeaderboard(PlayerInput input) {
        final Player player = input.player();
        final String name = input.get(this.leaderboard);
        final Optional<Leaderboard<?, ?>> leaderboard = leaderboards.getViewableByName(name);
        if (leaderboard.isEmpty() || !leaderboard.get().isViewable()) {
            UtilMessage.message(player, "core.prefix.stats", "core.command.leaderboard.not_found",
                    Component.text(name, NamedTextColor.YELLOW));
            return;
        }
        new LeaderboardMenu<>(player, leaderboard.get(), null).show(player);
    }
}
