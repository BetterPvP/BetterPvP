package me.mykindos.betterpvp.core.client.punishments.rules.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.punishments.menu.RuleMenu;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import org.bukkit.entity.Player;

/**
 * {@code /rules} opens the server rules.
 */
@Singleton
public class RuleCommand extends BrigadierCommand {

    private final RuleManager ruleManager;

    @Inject
    public RuleCommand(ClientManager clientManager, RuleManager ruleManager) {
        super(clientManager, "rules", "core.command.rule.description");
        this.ruleManager = ruleManager;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        new RuleMenu(ruleManager, null).show(player);
    }
}
