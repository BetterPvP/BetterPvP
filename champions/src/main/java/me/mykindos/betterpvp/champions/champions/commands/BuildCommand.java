package me.mykindos.betterpvp.champions.champions.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.builds.menus.ClassSelectionMenu;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.combat.RoleBowService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import org.bukkit.entity.Player;

/**
 * Opens the build editor.
 */
@Singleton
public class BuildCommand extends BrigadierCommand {

    private final BuildManager buildManager;
    private final ChampionsSkillManager championsSkillManager;
    private final RoleManager roleManager;
    private final RoleBowService roleBowService;

    @Inject
    public BuildCommand(ClientManager clientManager, BuildManager buildManager, ChampionsSkillManager championsSkillManager,
                        RoleManager roleManager, RoleBowService roleBowService) {
        super(clientManager, "build", "champions.command.build.description");
        this.buildManager = buildManager;
        this.championsSkillManager = championsSkillManager;
        this.roleManager = roleManager;
        this.roleBowService = roleBowService;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        new ClassSelectionMenu(player, buildManager, championsSkillManager, roleManager, roleBowService, null).show(player);
    }
}
