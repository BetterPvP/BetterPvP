package me.mykindos.betterpvp.core.framework.economy.ledger;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.net.MessageBus;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.ledger.LedgerAccounts;
import me.mykindos.betterpvp.ledger.LedgerReceipt;
import me.mykindos.betterpvp.ledger.LedgerStatus;
import me.mykindos.betterpvp.ledger.LedgerTransport;
import me.mykindos.betterpvp.ledger.NatsLedgerTransport;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Wiring for the ledger, and the only place its implementation is chosen. A server with role {@code all} is the
 * whole economy and keeps its own ledger. Every other role asks the ledger service over the server's NATS
 * connection.
 * <p>
 * A networked server that cannot reach NATS still uses the service ledger, which then refuses every movement. A
 * local ledger there would let two servers each hold a different balance for one player.
 */
@CustomLog
@Module
public final class LedgerModule {

    private LedgerModule() {
    }

    @Provides
    @Singleton
    static Ledger ledger(@NotNull RoleGate roles, @NotNull DatabaseLedgerJournal journal, @NotNull NatsConnection nats,
                         @NotNull Core core, @NotNull MessageBus bus, @NotNull Provider<ClientManager> clients) {
        if (roles.getRole() == ServerRole.ALL) {
            return new InProcessLedger(journal);
        }

        final LedgerTransport transport;
        if (nats.isUsable()) {
            transport = new NatsLedgerTransport(nats.getConnection(), nats.prefix(),
                    core.getConfig().getOrSaveString("core.info.server", "unknown"), Duration.ofSeconds(2));
        } else {
            transport = unreachable();
            log.error("NATS cannot be reached, so coins cannot move on this server").submit();
        }
        return new ServiceLedger(transport, task -> UtilServer.runTask(core, task), bus,
                account -> heldHere(clients.get(), account));
    }

    /**
     * The cached balance of a player online on this server, which follows the ledger wherever they are paid. Asked on
     * the bus thread, so it only reads.
     */
    static @Nullable LedgerBalance heldHere(@NotNull ClientManager clients, @NotNull String account) {
        if (!LedgerAccounts.isPlayer(account)) {
            return null;
        }
        final UUID player;
        try {
            player = LedgerAccounts.playerOf(account);
        } catch (IllegalArgumentException ex) {
            return null;
        }
        if (Bukkit.getPlayer(player) == null) {
            return null;
        }
        return clients.search().online(player).map(client -> LedgerParty.of(client.getGamer()).getBalance())
                .orElse(null);
    }

    private static @NotNull LedgerTransport unreachable() {
        return new LedgerTransport() {
            @Override
            public @NotNull CompletableFuture<LedgerReceipt> ask(@NotNull String topic, @NotNull Map<String, String> payload) {
                return CompletableFuture.completedFuture(LedgerReceipt.of(LedgerStatus.UNAVAILABLE));
            }

            @Override
            public boolean isAvailable() {
                return false;
            }
        };
    }
}
