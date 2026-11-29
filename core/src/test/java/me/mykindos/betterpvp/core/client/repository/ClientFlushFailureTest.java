package me.mykindos.betterpvp.core.client.repository;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.ClientConfig;
import me.mykindos.betterpvp.core.client.events.ClientQuitEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.IStat;
import me.mykindos.betterpvp.core.combat.attack.MeleeCombatSettings;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.database.AsyncDSLContext;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.server.Realm;
import org.bukkit.entity.Player;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A write that fails must not pass for a flush that landed, or the lease is released with the data lost. */
class ClientFlushFailureTest {

    private final UUID id = UUID.randomUUID();
    private final Database database = mock(Database.class);
    private final AsyncDSLContext async = mock(AsyncDSLContext.class);
    private final Client client = mock(Client.class);
    private ClientSQLLayer layer;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        when(database.getDslContext()).thenReturn(DSL.using(SQLDialect.POSTGRES));
        when(database.getAsyncDslContext()).thenReturn(async);
        // The database times out on the first batch and is back for the next
        when(async.executeAsyncVoid(any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("timed out")))
                .thenReturn(CompletableFuture.completedFuture(null));
        when(client.getId()).thenReturn(7L);
        when(client.getUuid()).thenReturn(id.toString());

        layer = new ClientSQLLayer(database, null, null, null, null, FixedConfig.of(ClientConfig.read(new ExtendedYamlConfiguration())));
    }

    @Test
    void aFailedPropertyWriteFailsTheFlushAndStaysQueued() {
        layer.saveProperty(client, "CHAT_ENABLED", false);

        assertThrows(CompletionException.class, () -> layer.processPropertyUpdates(id, true).join());
        assertEquals(Set.of("CHAT_ENABLED"), layer.pendingClientProperties(id));

        layer.processPropertyUpdates(id, true).join();
        assertEquals(Set.of(), layer.pendingClientProperties(id));
    }

    @Test
    void aFailedStatWriteFailsTheFlushAndHandsTheGainsBack() {
        final IStat kills = mock(IStat.class);
        when(kills.getStatType()).thenReturn("kills");
        final StatContainer container = mock(StatContainer.class);
        when(container.getClient()).thenReturn(client);
        when(container.takeUnsaved()).thenReturn(Map.of(kills, 5L));
        when(client.getStatContainer()).thenReturn(container);
        final Realm realm = mock(Realm.class);

        assertThrows(CompletionException.class, () -> layer.processStatUpdates(Set.of(client), realm).join());
        verify(container).giveBack(Map.of(kills, 5L));
    }

    @Test
    void quittingQueuesPlaytimeBeforeTheSchedulerTicks() {
        final ClientManager manager = mock(ClientManager.class);
        final ClientListener listener = new ClientListener(mock(Core.class), manager, mock(MeleeCombatSettings.class),
                FixedConfig.of(ClientConfig.read(new ExtendedYamlConfiguration())));
        final Gamer gamer = mock(Gamer.class);
        when(client.getGamer()).thenReturn(gamer);
        when(client.getProperty(ClientProperty.TIME_PLAYED)).thenReturn(Optional.of(1_000L));
        when(gamer.getProperty(any(Enum.class))).thenReturn(Optional.of(1_000L));
        when(client.getConnectionTime()).thenReturn(System.currentTimeMillis() - 60_000);

        final Player player = mock(Player.class);
        when(player.getName()).thenReturn("Steve");
        when(player.getUniqueId()).thenReturn(id);

        listener.onClientQuit(new ClientQuitEvent(client, player));

        verify(manager).saveProperty(eq(client), eq(ClientProperty.TIME_PLAYED.name()), anyLong());
        verify(manager).saveProperty(eq(client), eq(ClientProperty.LAST_LOGIN.name()), anyLong());
        verify(manager).saveGamerProperty(eq(gamer), eq("TIME_PLAYED"), anyLong());
    }
}
