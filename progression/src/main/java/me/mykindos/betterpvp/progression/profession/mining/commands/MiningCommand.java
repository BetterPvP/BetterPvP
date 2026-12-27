package me.mykindos.betterpvp.progression.profession.mining.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.skill.menu.MiningMenu;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.entity.Player;

/**
 * Opens the executor's mining skill tree, saving their build when it closes.
 */
@Singleton
public class MiningCommand extends BrigadierCommand {

    private final MiningHandler miningHandler;
    private final ProfessionProfileManager profileManager;
    private final ProfessionNodeManager professionNodeManager;

    @Inject
    public MiningCommand(ClientManager clientManager, MiningHandler miningHandler, ProfessionProfileManager profileManager,
                          ProfessionNodeManager professionNodeManager) {
        super(clientManager, "mining", "progression.command.mining.description");
        this.miningHandler = miningHandler;
        this.profileManager = profileManager;
        this.professionNodeManager = professionNodeManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        profileManager.getObject(player.getUniqueId().toString()).ifPresent(profile ->
                new MiningMenu(miningHandler, profile, professionNodeManager).show(player).addCloseHandler(() ->
                        profileManager.getRepository().updateBuildForGamer(player.getUniqueId(),
                                profile.getProfessionDataMap().get("Mining").getBuild())));
    }
}
