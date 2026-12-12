package me.mykindos.betterpvp.progression.profile.repository;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.playerstate.session.PlayerDataFlushesFixture;
import me.mykindos.betterpvp.progression.profile.ProfessionProfile;
import org.jooq.DSLContext;
import org.jooq.TableLike;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A profile is only trusted once its experience has really been read. */
class ProfessionProfileLoadTest {

    @Test
    void aProfileWhoseExperienceCouldNotBeReadIsNotLoaded() {
        final UUID id = UUID.randomUUID();
        final Database database = mock(Database.class);
        final DSLContext dsl = mock(DSLContext.class);
        when(database.getDslContext()).thenReturn(dsl);
        when(dsl.selectFrom(any(TableLike.class))).thenThrow(new IllegalStateException("connection reset"));
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(id)).thenReturn(Optional.of(mock(Client.class)));

        final ProfessionProfile profile = new ProfessionProfileRepository(database, clients, () -> null, null,
                PlayerDataFlushesFixture.create()).loadProfileForGamer(id);

        // A loaded profile with no experience would have its next gain written over the real total
        assertFalse(profile.isLoaded());
    }
}
