package me.mykindos.betterpvp.shops.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.CommandInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.commands.loader.BrigadierShopsCommandLoader;
import me.mykindos.betterpvp.shops.commands.loader.ShopsCommandLoader;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * {@code /shops reload} reloads Shops' config, reloadables, shop items and commands.
 */
@Singleton
public class ShopsCommand extends BrigadierCommand {

    private final Shops shops;
    private final ShopsCommandLoader commandLoader;
    private final BrigadierShopsCommandLoader brigadierCommandLoader;
    private final ShopManager shopManager;

    @Inject
    public ShopsCommand(ClientManager clientManager, Shops shops, ShopsCommandLoader commandLoader,
                        BrigadierShopsCommandLoader brigadierCommandLoader, ShopManager shopManager) {
        super(clientManager, "shops", "shops.command.shops.description");
        this.shops = shops;
        this.commandLoader = commandLoader;
        this.brigadierCommandLoader = brigadierCommandLoader;
        this.shopManager = shopManager;
        getAliases().add("shop");
        anySender(this::reload, literal("reload"));
    }

    private void reload(CommandInput input) {
        shops.reload();
        shops.getReloadables().forEach(Reloadable::reload);

        shopManager.loadShopItems();
        brigadierCommandLoader.reload();
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        commandLoader.reload(shops.getClass().getPackageName());

        UtilMessage.message(input.sender(), "shops.prefix", "shops.command.reload.success");
    }
}
