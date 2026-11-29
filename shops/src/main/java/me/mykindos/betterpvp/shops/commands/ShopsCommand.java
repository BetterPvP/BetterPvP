package me.mykindos.betterpvp.shops.commands;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.command.IConsoleCommand;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import me.mykindos.betterpvp.shops.Shops;
import me.mykindos.betterpvp.shops.shops.ShopManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Singleton
public class ShopsCommand extends Command implements IConsoleCommand {

    @Inject
    public ShopsCommand(ReloadCommand reloadCommand) {
        aliases.add("shop");
        subCommands.add(reloadCommand);
    }

    @Override
    public String getName() {
        return "shops";
    }

    @Override
    public String getDescription() {
        return "shops.command.shops.description";
    }

    @Override
    public void execute(Player player, Client client, String... args) {}

    @Override
    public void execute(CommandSender sender, String[] args) {}

    @Override
    public boolean informInsufficientRank() {
        return true;
    }

    @Override
    public Rank getRequiredRank() {
        return Rank.ADMIN;
    }

    @Singleton
    static class ReloadCommand extends Command implements IConsoleCommand {

        private final Shops shops;
        private final ShopManager shopManager;

        @Inject
        ReloadCommand(Shops shops, ShopManager shopManager) {
            this.shops = shops;
            this.shopManager = shopManager;
        }

        @Override
        public String getName() {
            return "reload";
        }

        @Override
        public String getDescription() {
        return "shops.command.reload.description";
    }

        @Override
        public void execute(Player player, Client client, String... args) {
            execute(player, args);
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            shops.reload();
            shops.getReloadables().forEach(Reloadable::reload);

            shopManager.loadShopItems();
            shops.reloadCommands();

            UtilMessage.message(sender, "shops.prefix", "shops.command.reload.success");
        }
    }

}
