package me.mykindos.betterpvp.core.client.achievements.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.achievements.display.AchievementScopeMenu;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
@CustomLog
public class AchievementsCommand extends Command implements IConsoleCommand {
    private final AchievementManager achievementManager;
    private final RealmManager realmManager;

    @Inject
    AchievementsCommand(AchievementManager achievementManager, RealmManager realmManager) {
        this.achievementManager = achievementManager;
        this.realmManager = realmManager;
    }

    @Override
    public String getName() {
        return "achievements";
    }

    @Override
    public String getDescription() {
        return "core.command.achievements.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        new AchievementScopeMenu(client, achievementManager, realmManager, null).show(player);
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        sender.sendMessage(achievementManager.getObjects().toString());
    }
}
