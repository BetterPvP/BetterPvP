package me.mykindos.betterpvp.shops.auctionhouse.commands;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.brigadier.BrigadierCommand;
import me.mykindos.betterpvp.core.command.brigadier.PlayerInput;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.shops.auctionhouse.AuctionManager;
import me.mykindos.betterpvp.shops.auctionhouse.menu.AuctionHouseMenu;
import org.bukkit.entity.Player;

/**
 * Opens the auction house, out of combat and in the main world unless the executor is administrating.
 */
@Singleton
public class AuctionHouseCommand extends BrigadierCommand {

    private final AuctionManager auctionManager;

    @Inject
    public AuctionHouseCommand(ClientManager clientManager, AuctionManager auctionManager) {
        super(clientManager, "auctionhouse", "shops.command.auction-house.description");
        this.auctionManager = auctionManager;
        getAliases().add("ah");
        playerOnly(this::run);
    }

    private void run(PlayerInput input) {
        final Player player = input.player();
        final Client client = input.client();
        if (!client.isAdministrating()) {
            if (client.getGamer().isInCombat()) {
                UtilMessage.message(player, "shops.prefix", "shops.command.auctionhouse.no-combat");
                return;
            }
            if (!player.getWorld().getName().equalsIgnoreCase(BPvPWorld.MAIN_WORLD_NAME)) {
                UtilMessage.message(player, "shops.prefix", "shops.command.auctionhouse.invalid-world");
                return;
            }
        }
        new AuctionHouseMenu(auctionManager).show(player);
    }
}
