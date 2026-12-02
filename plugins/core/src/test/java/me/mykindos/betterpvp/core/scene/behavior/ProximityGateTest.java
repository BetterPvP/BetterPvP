package me.mykindos.betterpvp.core.scene.behavior;

import me.mykindos.betterpvp.core.scene.SceneObject;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A proximity gate only ticks its behaviour while a player is near, checking once a second")
class ProximityGateTest {

    private final World world = mock(World.class);
    private final SceneObject owner = mock(SceneObject.class);
    private final SceneBehavior inner = mock(SceneBehavior.class);
    private final List<Player> players = new ArrayList<>();

    ProximityGateTest() {
        final Entity entity = mock(Entity.class);
        when(entity.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(owner.getEntity()).thenReturn(entity);
        when(owner.isMaterialized()).thenReturn(true);
        when(world.getPlayers()).thenReturn(players);
    }

    @Test
    @DisplayName("a player within the radius lets the behaviour tick, one beyond it doesn't")
    void onlyNearPlayersCount() {
        final ProximityGate gate = new ProximityGate(owner, 10, inner);
        players.add(playerAt(20));

        gate.tick();
        verify(inner, never()).tick();

        players.add(playerAt(5));
        for (int tick = 0; tick < 19; tick++) {
            gate.tick();
        }
        verify(inner, never()).tick();
        gate.tick();
        gate.tick();
        verify(inner, times(2)).tick();
    }

    @Test
    @DisplayName("an owner that isn't in the world gates everything, and start and stop pass straight through")
    void anUnmaterialisedOwnerGatesEverything() {
        when(owner.isMaterialized()).thenReturn(false);
        players.add(playerAt(1));
        final ProximityGate gate = new ProximityGate(owner, 10, inner);

        gate.start();
        gate.tick();
        gate.stop();

        verify(inner).start();
        verify(inner, never()).tick();
        verify(inner).stop();
    }

    private Player playerAt(double x) {
        final Player player = mock(Player.class);
        when(player.getLocation()).thenReturn(new Location(world, x, 64, 0));
        return player;
    }
}
