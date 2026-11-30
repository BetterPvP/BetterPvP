package me.mykindos.betterpvp.clans.clans.writer;

import dagger.Module;
import dagger.Provides;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanLocks;
import me.mykindos.betterpvp.clans.clans.core.storage.LocalClanInventories;
import me.mykindos.betterpvp.clans.clans.core.storage.LockAnswer;
import me.mykindos.betterpvp.clans.clans.core.storage.NatsClanLocks;
import me.mykindos.betterpvp.clans.clans.core.storage.ServiceClanInventories;
import me.mykindos.betterpvp.core.framework.net.NatsConnection;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Chooses how clans and their coins are written. A server with role {@code all} is a network of one and writes them
 * itself. Every other role writes through the Clans service and the ledger service, eagerly so it is listening for
 * changes from the start, and locks clan vaults and mailboxes across every server.
 */
/**
 * Role ALL writes clans and their coins on the server itself. Every other role writes through the clans and ledger
 * services, and builds its writer and bank as Clans starts so it hears changes from the first moment.
 */
@CustomLog
@Module
public abstract class ClanWritingModule {

    private ClanWritingModule() {
    }

    /** Whether this server writes through the services rather than its own tables. */
    public static boolean networked(@NotNull ServerRole role) {
        return role != ServerRole.ALL;
    }

    @Provides
    @Singleton
    static ClanWriter writer(@NotNull RoleGate roles, @NotNull Provider<LocalClanWriter> local,
                             @NotNull Provider<ServiceClanWriter> service) {
        return networked(roles.getRole()) ? service.get() : local.get();
    }

    @Provides
    @Singleton
    static ClanBank bank(@NotNull RoleGate roles, @NotNull Provider<LocalClanBank> local,
                         @NotNull Provider<ServiceClanBank> service) {
        return networked(roles.getRole()) ? service.get() : local.get();
    }

    @Provides
    @Singleton
    static ClanInventories inventories(@NotNull RoleGate roles, @NotNull Provider<LocalClanInventories> local,
                                       @NotNull Provider<ServiceClanInventories> service) {
        return networked(roles.getRole()) ? service.get() : local.get();
    }

    /** Only asked for by a networked server. One that cannot reach NATS keeps every vault and mailbox closed. */
    @Provides
    @Singleton
    static ClanLocks locks(@NotNull NatsConnection nats) {
        final NatsClanLocks locks = nats.isUsable()
                ? NatsClanLocks.open(nats.getConnection(), nats.prefix(), nats.replicas(), Duration.ofSeconds(30))
                : null;
        if (locks != null) {
            return locks;
        }
        log.error("Clan locks cannot be reached, so clan vaults and mailboxes stay closed on this server").submit();
        return new ClanLocks() {
            @Override
            public @NotNull CompletableFuture<LockAnswer> take(@NotNull String key, @NotNull String holder) {
                return CompletableFuture.completedFuture(LockAnswer.unreachable());
            }

            @Override
            public void release(@NotNull String key) {
            }
        };
    }
}
