package me.mykindos.betterpvp.core.trade;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Two traders' gamers and a currency whose balances the test holds, for trade tests on a mock server. */
final class TradeFixture {

    final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    final Coins coins = new Coins();

    /** Gives {@code player} a gamer holding {@code balance} coins. */
    Gamer gamer(Player player, int balance) {
        final Gamer gamer = mock(Gamer.class);
        when(clientManager.search().online(player).getGamer()).thenReturn(gamer);
        coins.balances.put(gamer, balance);
        return gamer;
    }

    /** A currency held in memory, which can be told to refuse a transfer. */
    static final class Coins implements TradeCurrency {

        final Map<Gamer, Integer> balances = new HashMap<>();
        /** The transfer, counting from 1, that is refused, or 0 for none. */
        int refuseTransfer;
        private int transfers;

        int of(Gamer gamer) {
            return balances.getOrDefault(gamer, 0);
        }

        @Override
        public @NotNull String getKey() {
            return "coins";
        }

        @Override
        public @NotNull Component getDisplayName() {
            return Component.text("Coins");
        }

        @Override
        public @NotNull Material getIcon() {
            return Material.GOLD_INGOT;
        }

        @Override
        public int getBalance(@NotNull Gamer gamer) {
            return of(gamer);
        }

        @Override
        public @NotNull CompletableFuture<Boolean> transfer(@NotNull Gamer from, @NotNull Gamer to, int amount) {
            if (++transfers == refuseTransfer || of(from) < amount) {
                return CompletableFuture.completedFuture(false);
            }
            balances.put(from, of(from) - amount);
            balances.put(to, of(to) + amount);
            return CompletableFuture.completedFuture(true);
        }
    }
}
