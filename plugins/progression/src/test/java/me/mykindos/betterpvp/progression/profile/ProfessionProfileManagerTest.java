package me.mykindos.betterpvp.progression.profile;

import me.mykindos.betterpvp.progression.profile.repository.ProfessionProfileRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A profile is held while its player is here, and not after they leave, whenever its load finishes. */
class ProfessionProfileManagerTest {

    private final UUID id = UUID.randomUUID();
    private final ProfessionProfileRepository repository = mock(ProfessionProfileRepository.class);
    private final ProfessionProfileManager manager = new ProfessionProfileManager(repository);

    @Test
    void aLoadThatLandsAfterThePlayerLeftHoldsNothing() {
        when(repository.loadProfileForGamer(id)).thenReturn(loaded());
        final Object session = manager.join(id);

        manager.leave(id);
        manager.loadProfile(id, session);

        assertTrue(manager.getObject(id.toString()).isEmpty());
    }

    @Test
    void aLoadThatFailsIsTriedAgainWhileThePlayerIsHere() {
        manager.retryDelay = Runnable::run;
        when(repository.loadProfileForGamer(id)).thenReturn(new ProfessionProfile(id), loaded());
        final Object session = manager.join(id);

        manager.loadProfile(id, session);

        verify(repository, times(2)).loadProfileForGamer(id);
        assertTrue(manager.getObject(id.toString()).orElseThrow().isLoaded());
    }

    @Test
    void aProfileThatNeverLoadsIsNotHeldAsLoaded() {
        manager.retryDelay = Runnable::run;
        when(repository.loadProfileForGamer(id)).thenReturn(new ProfessionProfile(id));

        manager.loadProfile(id, manager.join(id));

        assertFalse(manager.getObject(id.toString()).map(ProfessionProfile::isLoaded).orElse(false));
    }

    private ProfessionProfile loaded() {
        final ProfessionProfile profile = new ProfessionProfile(id);
        profile.setLoaded(true);
        return profile;
    }
}
