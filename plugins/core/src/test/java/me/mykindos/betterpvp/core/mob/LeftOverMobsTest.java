package me.mykindos.betterpvp.core.mob;

import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Mobs that would stay behind in a world")
class LeftOverMobsTest {

    private final Mobs mobs = mock(Mobs.class);
    private final LeftOverMobs leftOvers = new LeftOverMobs(mobs);
    private WorldMock world;
    private Entity ours;
    private Entity other;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("dungeon");
        ours = world.spawnEntity(world.getSpawnLocation(), EntityType.HUSK);
        other = world.spawnEntity(world.getSpawnLocation(), EntityType.COW);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("go before their world is saved and unloaded, and nothing else does")
    void unload() {
        when(mobs.isSpawnedHere(ours)).thenReturn(true);

        leftOvers.onUnload(new WorldUnloadEvent(world));

        assertFalse(ours.isValid());
        assertTrue(other.isValid());
    }

    @Test
    @DisplayName("go when they load after an earlier start of the server saved them")
    void load() {
        when(mobs.isLeftOver(ours)).thenReturn(true);

        leftOvers.onLoad(new EntitiesLoadEvent(world.getChunkAt(0, 0), List.of(ours, other)));

        assertFalse(ours.isValid());
        assertTrue(other.isValid());
    }
}
