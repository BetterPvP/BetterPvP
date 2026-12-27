package me.mykindos.betterpvp.progression.profession.fishing.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.menu.FishingMenu;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.entity.Player;

/**
 * Opens the executor's fishing skill tree, saving their build when it closes.
 */
@Singleton
public class FishingCommand extends BrigadierCommand {

    private final FishingHandler fishingHandler;
    private final ProfessionProfileManager profileManager;
    private final ProfessionNodeManager professionNodeManager;

    @Inject
    public FishingCommand(ClientManager clientManager, FishingHandler fishingHandler, ProfessionProfileManager profileManager,
                          ProfessionNodeManager professionNodeManager) {
        super(clientManager, "fishing", "progression.command.fishing.description");
        this.fishingHandler = fishingHandler;
        this.profileManager = profileManager;
        this.professionNodeManager = professionNodeManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        profileManager.getObject(player.getUniqueId().toString()).ifPresent(profile ->
                new FishingMenu(fishingHandler, profile, professionNodeManager).show(player).addCloseHandler(() ->
                        profileManager.getRepository().updateBuildForGamer(player.getUniqueId(),
                                profile.getProfessionDataMap().get("Fishing").getBuild())));
    }
}
