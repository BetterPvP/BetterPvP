package me.mykindos.betterpvp.core.framework.net;

import me.mykindos.betterpvp.network.protocol.TransferMessages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Transfer by asking on the bus, where the proxy holding the player sends them on. */
public class BusPlayerTransfer implements PlayerTransfer {

    private final MessageBus bus;

    public BusPlayerTransfer(@NotNull MessageBus bus) {
        this.bus = bus;
    }

    @Override
    public @NotNull CompletableFuture<Boolean> transfer(@NotNull Player traveller, @NotNull String server) {
        if (!bus.isAvailable()) {
            return CompletableFuture.completedFuture(false);
        }
        bus.publish(BusMessage.of(TransferMessages.TRANSFER, Map.of(
                TransferMessages.PLAYER, traveller.getUniqueId().toString(),
                TransferMessages.SERVER, server)));
        return CompletableFuture.completedFuture(true);
    }

    @Override
    public boolean isAvailable() {
        return bus.isAvailable();
    }
}
