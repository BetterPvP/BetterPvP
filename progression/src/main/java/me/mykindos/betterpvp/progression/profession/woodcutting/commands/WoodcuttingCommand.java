package me.mykindos.betterpvp.progression.profession.woodcutting.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.menu.WoodcuttingMenu;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.entity.Player;

/**
 * Opens the executor's woodcutting skill tree, saving their build when it closes.
 */
@Singleton
public class WoodcuttingCommand extends BrigadierCommand {

    private final WoodcuttingHandler woodcuttingHandler;
    private final ProfessionProfileManager profileManager;
    private final ProfessionNodeManager professionNodeManager;

    @Inject
    public WoodcuttingCommand(ClientManager clientManager, WoodcuttingHandler woodcuttingHandler, ProfessionProfileManager profileManager,
                          ProfessionNodeManager professionNodeManager) {
        super(clientManager, "woodcutting", "progression.command.woodcutting.description");
        this.woodcuttingHandler = woodcuttingHandler;
        this.profileManager = profileManager;
        this.professionNodeManager = professionNodeManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        profileManager.getObject(player.getUniqueId().toString()).ifPresent(profile ->
                new WoodcuttingMenu(woodcuttingHandler, profile, professionNodeManager).show(player).addCloseHandler(() ->
                        profileManager.getRepository().updateBuildForGamer(player.getUniqueId(),
                                profile.getProfessionDataMap().get("Woodcutting").getBuild())));
    }
}
