package me.mykindos.betterpvp.core.client.profile;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.profile.menu.ProfileMenu;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import org.bukkit.entity.Player;

/**
 * {@code /profile} opens the executor's profile.
 */
@Singleton
public class ProfileCommand extends BrigadierCommand {

    private final AchievementManager achievementManager;
    private final RealmManager realmManager;

    @Inject
    public ProfileCommand(ClientManager clientManager, AchievementManager achievementManager, RealmManager realmManager) {
        super(clientManager, "profile", "core.command.profile.description");
        this.achievementManager = achievementManager;
        this.realmManager = realmManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        new ProfileMenu(input.client(), achievementManager, realmManager).show(player);
    }
}
