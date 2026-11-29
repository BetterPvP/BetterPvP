package me.mykindos.betterpvp.core.framework.net;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/** The transfer of a server that is the whole network, which has nowhere else to send anybody. */
public class LocalPlayerTransfer implements PlayerTransfer {

    @Override
    public @NotNull CompletableFuture<Boolean> transfer(@NotNull Player traveller, @NotNull String server) {
        return CompletableFuture.completedFuture(false);
    }

    @Override
    public boolean isAvailable() {
        return false;
    }
}
