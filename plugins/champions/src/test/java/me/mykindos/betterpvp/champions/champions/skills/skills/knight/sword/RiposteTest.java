package me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword;

import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@DisplayName("Riposte's shield window")
class RiposteTest {

    private final UUID id = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
        when(player.getUniqueId()).thenReturn(id);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("dying while blocking leaves the next use a full window")
    void dyingWhileBlockingLeavesTheNextUseAFullWindow() throws InterruptedException {
        final ArmedRiposte riposte = new ArmedRiposte(1.0);

        riposte.arm(id);
        when(player.isHandRaised()).thenReturn(true);
        riposte.onUpdate();
        // Longer than the window, so a timer left from this raise would fail the next one at once
        Thread.sleep(1100);
        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(player);
        when(death.getPlayer()).thenReturn(player);
        riposte.onDeath(death);
        riposte.onRiposteDeath(death);

        riposte.arm(id);
        riposte.onUpdate();
        riposte.onUpdate();

        assertTrue(riposte.isArmed(id), "Riposte failed at once instead of opening a new window");
    }

    @Test
    @DisplayName("a 1.5 second duration gives a 1500 ms window")
    void aFractionalDurationKeepsItsMilliseconds() {
        assertEquals(1500L, new ArmedRiposte(1.5).getWindowMillis(1));
    }

    /**
     * Arms Riposte without its sounds and particles, which need a running server, and plays at level 1.
     */
    private static final class ArmedRiposte extends Riposte {

        ArmedRiposte(double duration) {
            super(champions(duration), mock(ChampionsManager.class));
        }

        void arm(UUID player) {
            active.add(player);
        }

        boolean isArmed(UUID player) {
            return active.contains(player);
        }

        @Override
        protected int getLevel(Player player) {
            return 1;
        }

        private static Champions champions(double duration) {
            final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
            config.set("skills.knight.riposte.baseDuration", duration);
            final Champions champions = mock(Champions.class);
            when(champions.getConfig("skills/skills")).thenReturn(config);
            return champions;
        }

    }

}
