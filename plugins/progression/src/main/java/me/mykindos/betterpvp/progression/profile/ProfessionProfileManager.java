package me.mykindos.betterpvp.progression.profile;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.progression.profile.repository.ProfessionProfileRepository;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executor;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.Map;

@Singleton
public class ProfessionProfileManager extends Manager<String, ProfessionProfile> {

    @Getter
    private final ProfessionProfileRepository repository;

    @Inject
    public ProfessionProfileManager(ProfessionProfileRepository repository) {
        this.repository = repository;
    }

    /** Each player here and the session their profile belongs to. */
    private final Map<UUID, Object> sessions = new ConcurrentHashMap<>();
    /** Runs a load tried again after one failed. */
    Executor retryDelay = CompletableFuture.delayedExecutor(5, TimeUnit.SECONDS);

    /** Starts the player's session as they join, before their profile loads. Main thread. */
    public @NotNull Object join(@NotNull UUID uuid) {
        final Object session = new Object();
        sessions.put(uuid, session);
        return session;
    }

    /** Ends the player's session and lets go of their profile, so a load still on its way keeps nothing. */
    public synchronized void leave(@NotNull UUID uuid) {
        sessions.remove(uuid);
        removeObject(uuid.toString());
    }

    /**
     * Loads the player's profile for {@code session}. A load that fails is tried again a few times while the player is
     * still here. A profile that never loads is held as unloaded, so its gains are not written.
     */
    public void loadProfile(@NotNull UUID uuid, @NotNull Object session) {
        load(uuid, session, 5);
    }

    /**
     * Loads the profile of a player already here again. Their queued progress is written first, or the next gain would
     * queue the older stored total over it.
     */
    public @NotNull CompletableFuture<Void> reloadProfile(@NotNull UUID uuid) {
        final Object session = join(uuid);
        return repository.flush(uuid).thenRunAsync(() -> loadProfile(uuid, session));
    }

    private void load(UUID uuid, Object session, int attempts) {
        final ProfessionProfile profile = repository.loadProfileForGamer(uuid);
        synchronized (this) {
            if (sessions.get(uuid) != session) {
                return;
            }
            addObject(uuid.toString(), profile);
        }
        if (!profile.isLoaded() && attempts > 1) {
            CompletableFuture.runAsync(() -> load(uuid, session, attempts - 1), retryDelay);
        }
    }

}
