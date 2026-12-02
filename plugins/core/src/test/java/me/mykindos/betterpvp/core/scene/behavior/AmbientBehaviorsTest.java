package me.mykindos.betterpvp.core.scene.behavior;

import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Ambient sounds and particles repeat on their interval, and bobbing and spinning move the body")
class AmbientBehaviorsTest {

    private final World world = mock(World.class);
    private final Entity entity = mock(Entity.class);
    private final SceneObject owner = mock(SceneObject.class);

    AmbientBehaviorsTest() {
        when(owner.getEntity()).thenReturn(entity);
        when(owner.isMaterialized()).thenReturn(true);
        when(entity.getLocation()).thenAnswer(invocation -> new Location(world, 1, 64, 1, 90f, 10f));
    }

    @Test
    @DisplayName("a sound plays on the first tick and then once every interval, and never while unloaded")
    void soundsRepeatOnTheirInterval() {
        final SoundEffect sound = mock(SoundEffect.class);
        final AmbientSoundBehavior behavior = new AmbientSoundBehavior(owner, sound, 3);

        for (int tick = 0; tick < 7; tick++) {
            behavior.tick();
        }
        verify(sound, times(3)).play(any(Location.class));

        when(owner.isMaterialized()).thenReturn(false);
        for (int tick = 0; tick < 6; tick++) {
            behavior.tick();
        }
        verify(sound, times(3)).play(any(Location.class));
    }

    @Test
    @DisplayName("particles spawn at the body plus the offset, once every interval")
    void particlesRepeatAtTheOffset() {
        final AmbientParticleBehavior behavior = new AmbientParticleBehavior(owner, Particle.FLAME, 5, 0.2,
                new Vector(0, 2, 0), 0);

        behavior.tick();
        behavior.tick();

        final ArgumentCaptor<Location> at = ArgumentCaptor.forClass(Location.class);
        verify(world, times(2)).spawnParticle(eq(Particle.FLAME), at.capture(), eq(5), eq(0.2), eq(0.2), eq(0.2),
                eq(0.0));
        assertEquals(66, at.getValue().getY());

        when(owner.isMaterialized()).thenReturn(false);
        behavior.tick();
        verify(world, times(2)).spawnParticle(any(Particle.class), any(Location.class), anyInt(), anyDouble(),
                anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    @DisplayName("bobbing rises and falls around where the body first stood, by the amplitude")
    void bobbingStaysAroundItsRest() {
        final BobBehavior behavior = new BobBehavior(owner, 0.5, 1);

        for (int tick = 0; tick < 5; tick++) {
            behavior.tick();
        }

        final ArgumentCaptor<Location> to = ArgumentCaptor.forClass(Location.class);
        verify(entity, times(5)).teleport(to.capture());
        final List<Double> heights = to.getAllValues().stream().map(Location::getY).toList();
        assertEquals(64.5, heights.get(4), 1e-9);
        heights.forEach(height -> assertEquals(64, height, 0.5 + 1e-9));
    }

    @Test
    @DisplayName("spinning turns from the body's facing by the rate each tick, keeping its pitch")
    void spinningTurnsEachTick() {
        final SpinBehavior behavior = new SpinBehavior(owner, 40);

        behavior.start();
        behavior.tick();
        behavior.tick();

        verify(entity).setRotation(92f, 10f);
        verify(entity).setRotation(94f, 10f);

        when(owner.isMaterialized()).thenReturn(false);
        behavior.tick();
        verify(entity, never()).setRotation(eq(96f), anyFloat());
        verify(owner, atLeastOnce()).isMaterialized();
    }
}
