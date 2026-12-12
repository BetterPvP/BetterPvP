package me.mykindos.betterpvp.core.client.network;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.punishments.Punishment;
import me.mykindos.betterpvp.core.client.repository.ClientLoads;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.repository.ClientWrites;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reads a player's record again when another server announces a change to it.
 * <p>
 * A copy held for a player who is not on this server is replaced as a whole. A player on this server keeps what this
 * server wrote and has not saved yet, and takes only the part that changed, through the same events a local change
 * fires.
 */
@Singleton
public class ClientRefresh {

    private final Core core;
    private final ClientManager clientManager;
    private final ClientLoads loads;
    private final ClientWrites writes;

    @Inject
    ClientRefresh(@NotNull Core core, @NotNull ClientManager clientManager, @NotNull ClientLoads loads,
                  @NotNull ClientWrites writes, @NotNull PlayerChanges changes) {
        this.loads = loads;
        this.writes = writes;
        this.core = core;
        this.clientManager = clientManager;
        changes.listen(this::refresh);
    }

    private void refresh(@NotNull UUID id, @NotNull PlayerChange change) {
        if (clientManager.getStoredExact(id).isEmpty()) {
            return;
        }

        // A write of this server's own on its way could otherwise be read back as older than what is held
        clientManager.afterFlush(id).thenRun(() -> UtilServer.runTaskAsync(core, () ->
                loads.byUuid(id).ifPresent(stored ->
                        UtilServer.runTask(core, () -> apply(id, stored, change)))));
    }

    private void apply(@NotNull UUID id, @NotNull Client stored, @NotNull PlayerChange change) {
        final Client client = clientManager.getStoredExact(id).orElse(null);
        if (client == null) {
            return;
        }
        if (!client.isLoaded()) {
            client.copy(stored);
            return;
        }

        switch (change) {
            case RANK -> client.setRank(stored.getRank());
            case STATS -> client.getStatContainer().refresh(stored.getStatContainer().getStats());
            case PUNISHMENTS -> {
                final List<Punishment> received = added(client.getPunishments(), stored.getPunishments());
                client.getPunishments().clear();
                client.getPunishments().addAll(stored.getPunishments());
                received.stream()
                        .filter(Punishment::isActive)
                        .forEach(punishment -> punishment.getType().onReceive(id, punishment));
            }
            case PROPERTIES -> changed(client.getProperties().getMap(), stored.getProperties().getMap(),
                    writes.pendingClientProperties(id)).forEach((key, value) -> {
                final Object previous = client.getProperty(key).orElse(null);
                client.putProperty(key, value, true);
                UtilServer.callEvent(new ClientPropertyUpdateEvent(client, key, value, previous, true));
            });
        }
    }

    /** The punishments in {@code stored} that {@code held} does not have yet. */
    static @NotNull List<Punishment> added(@NotNull Collection<Punishment> held, @NotNull Collection<Punishment> stored) {
        final Set<Long> known = held.stream().map(Punishment::getId).collect(Collectors.toSet());
        return stored.stream().filter(punishment -> !known.contains(punishment.getId())).toList();
    }

    /** The stored values that differ from what is held, leaving out keys this server has yet to save. */
    static @NotNull Map<String, Object> changed(@NotNull Map<String, Object> held, @NotNull Map<String, Object> stored,
                                                @NotNull Set<String> pending) {
        final Map<String, Object> changed = new HashMap<>();
        stored.forEach((key, value) -> {
            if (!pending.contains(key) && !Objects.equals(held.get(key), value)) {
                changed.put(key, value);
            }
        });
        return changed;
    }
}
