package me.mykindos.betterpvp.core.client.achievements.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.mykindos.betterpvp.core.client.achievements.display.AchievementScopeMenu;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /achievements} opens the executor's achievements. From the console it prints the loaded achievements.
 */
@Singleton
public class AchievementsCommand extends BrigadierCommand {

    private final AchievementManager achievementManager;
    private final RealmManager realmManager;

    @Inject
    public AchievementsCommand(ClientManager clientManager, AchievementManager achievementManager, RealmManager realmManager) {
        super(clientManager, "achievements", "core.command.achievements.description");
        this.achievementManager = achievementManager;
        this.realmManager = realmManager;
        anySender(this::run);
    }

    private void run(CommandInput input) throws CommandSyntaxException {
        final CommandSender sender = input.sender();
        if (!(input.context().getSource().getExecutor() instanceof Player player)) {
            sender.sendMessage(achievementManager.getObjects().toString());
            return;
        }
        new AchievementScopeMenu(getClientFromExecutor(input.context()), achievementManager, realmManager, null).show(player);
    }
}
