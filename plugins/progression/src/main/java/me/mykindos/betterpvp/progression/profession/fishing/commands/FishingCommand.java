package me.mykindos.betterpvp.progression.profession.fishing.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.menu.FishingMenu;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.entity.Player;

@Singleton
public class FishingCommand extends Command {

    private final FishingHandler fishingHandler;
    private final ProfessionProfileManager profileManager;
    private final ProfessionNodeManager professionNodeManager;

    @Inject
    public FishingCommand(FishingHandler fishingHandler, ProfessionProfileManager profileManager, ProfessionNodeManager professionNodeManager) {
        this.fishingHandler = fishingHandler;
        this.profileManager = profileManager;
        this.professionNodeManager = professionNodeManager;
    }

    @Override
    public String getName() {
        return "fishing";
    }

    @Override
    public String getDescription() {
        return "progression.command.fishing.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        if (args.length != 0) return;

        profileManager.getObject(player.getUniqueId().toString()).ifPresent(profile -> {
            new FishingMenu(fishingHandler, profile, professionNodeManager).show(player).addCloseHandler(() -> {
                profileManager.getRepository().updateBuildForGamer(player.getUniqueId(), profile.getProfessionDataMap().get("Fishing").getBuild());
            });
        });

    }
}
