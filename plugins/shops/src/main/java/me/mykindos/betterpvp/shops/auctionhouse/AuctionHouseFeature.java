package me.mykindos.betterpvp.shops.auctionhouse;

import jakarta.inject.Inject;
import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.framework.feature.Feature;
import me.mykindos.betterpvp.shops.auctionhouse.commands.AuctionHouseCommand;
import me.mykindos.betterpvp.shops.auctionhouse.commands.CancelAllAuctionsCommand;
import me.mykindos.betterpvp.shops.auctionhouse.listeners.AuctionListener;
import me.mykindos.betterpvp.shops.auctionhouse.listeners.AuctionStatListener;
import me.mykindos.betterpvp.shops.auctionhouse.listeners.RuneAuctionListener;
import org.bukkit.event.Listener;

import java.util.Collection;
import java.util.List;

/**
 * Listing, buying and expiring auctions, and the auction house commands.
 */
public final class AuctionHouseFeature implements Feature {

    private final List<Listener> listeners;
    private final List<Command> commands;

    @Inject
    AuctionHouseFeature(AuctionListener auctionListener, AuctionStatListener statListener,
                        RuneAuctionListener runeListener, AuctionHouseCommand auctionHouseCommand,
                        CancelAllAuctionsCommand cancelAllCommand) {
        this.listeners = List.of(auctionListener, statListener, runeListener);
        this.commands = List.of(auctionHouseCommand, cancelAllCommand);
    }

    @Override
    public Collection<Listener> listeners() {
        return listeners;
    }

    @Override
    public Collection<Command> commands() {
        return commands;
    }

}
