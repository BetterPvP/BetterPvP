package me.mykindos.betterpvp.champions.champions.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.commands.menu.KitMenu;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.entity.Player;

@Singleton
public class KitCommand extends Command {

    private final CooldownManager cooldownManager;
    private final RoleManager roleManager;
    private final ItemFactory itemFactory;
    private final TypedConfig<KitConfig> config;

    @Inject
    KitCommand(CooldownManager cooldownManager, RoleManager roleManager, ItemFactory itemFactory,
               TypedConfig<KitConfig> config) {
        this.cooldownManager = cooldownManager;
        this.roleManager = roleManager;
        this.itemFactory = itemFactory;
        this.config = config;
    }

    @Override
    public String getName() {
        return "kit";
    }

    @Override
    public String getDescription() {
        return "champions.command.kit.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {
        final KitMenu kitMenu = new KitMenu(roleManager, itemFactory, true);
        final KitConfig settings = config.get();
        if (client.hasRank(Rank.ADMIN) || !settings.isCooldownEnabled()) {
            kitMenu.show(player);
            return;
        }

        if (cooldownManager.use(player, "Kit", settings.getCooldownMinutes() * 60.0, true, false, false, false)){
            kitMenu.show(player);
        }
    }
}
