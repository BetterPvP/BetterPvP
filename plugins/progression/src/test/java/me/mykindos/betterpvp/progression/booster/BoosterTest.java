package me.mykindos.betterpvp.progression.booster;

import me.mykindos.betterpvp.core.components.professions.PlayerProgressionExperienceEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A booster adds a fifth to profession experience until it runs out, and survives the player rejoining. */
class BoosterTest {

    private static final long HOUR = 3_600_000L;

    private final UUID id = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private final BoosterRepository repository = mock(BoosterRepository.class);
    private final BoosterManager manager = new BoosterManager(repository);
    private final BoosterListener listener = new BoosterListener(manager, repository);

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(id);
    }

    @Test
    void noBoosterLeavesExperienceAlone() {
        assertEquals(50, gained(50), 1e-9);
    }

    @Test
    void anActiveBoosterAddsAFifth() {
        manager.activateBooster(id, HOUR);

        assertEquals(60, gained(50), 1e-9);
    }

    @Test
    void activatingIsSavedWithItsExpiry() {
        manager.activateBooster(id, HOUR);

        verify(repository).saveBooster(eq(id), anyLong());
        assertTrue(manager.getRemainingTime(id) > HOUR - 5_000);
    }

    @Test
    void aSecondBoosterExtendsTheFirst() {
        manager.activateBooster(id, HOUR);
        manager.activateBooster(id, HOUR);

        assertTrue(manager.getRemainingTime(id) > 2 * HOUR - 5_000);
    }

    @Test
    void aBoosterThatRanOutIsDropped() {
        manager.getActiveBoosters().put(id, System.currentTimeMillis() - HOUR);

        assertFalse(manager.hasBooster(id));
        assertEquals(0, manager.getRemainingTime(id));
        assertEquals(50, gained(50), 1e-9);
    }

    @Test
    void aNewBoosterAfterOneRanOutStartsFromNow() {
        manager.getActiveBoosters().put(id, System.currentTimeMillis() - HOUR);

        manager.activateBooster(id, HOUR);

        assertTrue(manager.getRemainingTime(id) <= HOUR);
        assertTrue(manager.getRemainingTime(id) > HOUR - 5_000);
    }

    @Test
    void rejoiningRestoresABoosterThatHasNotRunOut() {
        when(repository.getBoosterExpiry(id))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(System.currentTimeMillis() + HOUR)));

        listener.onPlayerJoin(new PlayerJoinEvent(player, Component.empty()));

        assertTrue(manager.hasBooster(id));
    }

    @Test
    void rejoiningDoesNotRestoreAnExpiredBooster() {
        when(repository.getBoosterExpiry(id))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(System.currentTimeMillis() - 1)));

        listener.onPlayerJoin(new PlayerJoinEvent(player, Component.empty()));

        assertFalse(manager.getActiveBoosters().containsKey(id));
    }

    @Test
    void leavingForgetsTheBoosterUntilTheyRejoin() {
        manager.activateBooster(id, HOUR);

        listener.onPlayerQuit(new PlayerQuitEvent(player, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));

        assertFalse(manager.hasBooster(id));
    }

    private double gained(double amount) {
        final PlayerProgressionExperienceEvent event = new PlayerProgressionExperienceEvent(player, "Mining", amount, 1, 1, false);
        listener.onExperienceGain(event);
        return event.getGainedExp();
    }
}
