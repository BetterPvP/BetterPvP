package me.mykindos.betterpvp.champions.champions.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.commands.menu.KitMenu;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.config.Config;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.entity.Player;

/**
 * Opens the kit menu. Below admin, it can only be opened once per cooldown.
 */
@Singleton
public class KitCommand extends BrigadierCommand {

    @Inject
    @Config(path = "command.kit.kitCooldown", defaultValue = "true")
    private boolean kitCooldown;

    @Inject
    @Config(path = "command.kit.kitCooldownMinutes", defaultValue = "60.0")
    private double kitCooldownMinutes;

    private final CooldownManager cooldownManager;
    private final RoleManager roleManager;
    private final ItemFactory itemFactory;

    @Inject
    public KitCommand(ClientManager clientManager, CooldownManager cooldownManager, RoleManager roleManager, ItemFactory itemFactory) {
        super(clientManager, "kit", "champions.command.kit.description");
        this.cooldownManager = cooldownManager;
        this.roleManager = roleManager;
        this.itemFactory = itemFactory;
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final KitMenu kitMenu = new KitMenu(roleManager, itemFactory, true);
        if (input.client().hasRank(Rank.ADMIN)
                || cooldownManager.use(player, "Kit", kitCooldownMinutes * 60.0, true, false, false, false)) {
            kitMenu.show(player);
        }
    }
}
