package me.mykindos.betterpvp.core.scene.effect;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Effect instructions become sounds and particles, and unreadable ones are skipped")
class SceneEffectRegistryTest {

    private SceneEffectRegistry registry;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        registry = new SceneEffectRegistry();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a sound plays at the origin with its volume and pitch")
    void soundsPlayAtTheOrigin() {
        final SceneEffect effect = registry.create(ScriptSpec.parse("sound;s=Block.Gravel.Step;v=0.4;p=1.1"));
        final World world = mock(World.class);
        final Location origin = mock(Location.class);
        when(origin.getWorld()).thenReturn(world);

        assertNotNull(effect);
        effect.play(origin);

        verify(world).playSound(origin, "minecraft:block.gravel.step", 0.4f, 1.1f);
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("particles with no data, colour, block or item data are all built")
    @ValueSource(strings = {
            "particle;t=flame;o=0.5;c=3;sp=0.1;r=60;force",
            "particle;t=FLAME",
            "particle;t=dust;color=255,0,0;size=2",
            "particle;t=block;material=stone",
            "particle;t=item;mat=diamond",
    })
    void particlesAreBuilt(String instruction) {
        assertNotNull(registry.create(ScriptSpec.parse(instruction)));
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("instructions missing what they need, or naming what doesn't exist, make no effect")
    @ValueSource(strings = {
            "sound;v=1",
            "particle;c=3",
            "particle;t=not_a_particle",
            "particle;t=block",
            "particle;t=block;material=not_a_block",
            "particle;t=vibration",
            "particle;t=flame;c=lots",
            "fireworks;t=big",
    })
    void unreadableInstructionsMakeNothing(String instruction) {
        assertNull(registry.create(ScriptSpec.parse(instruction)));
    }

    @Test
    @DisplayName("other features can add kinds, and kinds are known whatever their case")
    void kindsCanBeAdded() {
        final List<Location> played = new ArrayList<>();
        registry.register("Flash", spec -> played::add);

        assertTrue(registry.knows("FLASH"));
        assertTrue(registry.knows("sound"));
        assertFalse(registry.knows("thunder"));
        final Location origin = mock(Location.class);
        registry.create(ScriptSpec.parse("flash")).play(origin);
        assertEquals(List.of(origin), played);
    }
}
