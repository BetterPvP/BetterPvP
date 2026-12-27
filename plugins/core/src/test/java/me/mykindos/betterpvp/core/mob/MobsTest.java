package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Anima;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobType;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Spawning and finding Golem's mobs by their names")
class MobsTest {

    private final Core core = mock(Core.class);
    private final Plugin dungeons = mock(Plugin.class);
    private final Anima anima = mock(Anima.class);
    private final MobType king = mock(MobType.class);
    private final Mob spawned = mock(Mob.class);
    private final Mobs mobs = new Mobs(core, () -> Optional.of(anima));
    private WorldMock world;
    private org.bukkit.entity.Mob entity;
    private Location at;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("dungeon");
        at = new Location(world, 1, 70, 2);
        entity = (org.bukkit.entity.Mob) world.spawnEntity(at, EntityType.HUSK);
        when(king.getKey()).thenReturn(new NamespacedKey("dungeons", "king"));
        when(spawned.getEntity()).thenReturn(entity);
        when(spawned.getType()).thenReturn(king);
        when(anima.spawn(eq(king), any())).thenReturn(Optional.of(spawned));
        when(anima.spawn(eq(king), any(), any())).thenReturn(Optional.of(spawned));
        when(anima.mob(entity)).thenReturn(Optional.of(spawned));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Golem hears of our damage before the mobs that listen to it")
    void registers() {
        mobs.register(dungeons, List.of(king));

        final InOrder order = inOrder(anima);
        order.verify(anima).aboutEntity(eq(core), eq(DamageEvent.class), any());
        order.verify(anima).register(dungeons, king);
        assertThrows(IllegalArgumentException.class, () -> mobs.register(dungeons, List.of(king)));
    }

    @Test
    @DisplayName("a mob is found by its name in any case")
    void names() {
        mobs.register(dungeons, List.of(king));

        assertEquals(Optional.of(spawned), mobs.spawn("King", at, 1));
        assertTrue(mobs.is(entity, "KING"));
        assertFalse(mobs.is(entity, "queen"));
        assertFalse(mobs.is(mock(LivingEntity.class), "king"));
    }

    @Test
    @DisplayName("a name without a mob spawns nothing")
    void missing() {
        assertEquals(Optional.empty(), mobs.spawn("king", at, 1));
    }

    @Test
    @DisplayName("nothing is found or spawned while Golem's mobs are off")
    void off() {
        final Mobs without = new Mobs(core, Optional::empty);

        assertEquals(Optional.empty(), without.spawn("king", at, 1));
        assertEquals(Optional.empty(), without.find(entity));
        assertThrows(IllegalStateException.class, () -> without.register(dungeons, List.of(king)));
    }

    @Test
    @DisplayName("a mob has its level before it has its parts")
    void level() throws Exception {
        mobs.register(dungeons, List.of(king));

        mobs.spawn("king", at, 4);

        final ArgumentCaptor<byte[]> saved = ArgumentCaptor.forClass(byte[].class);
        verify(anima).spawn(eq(king), eq(at), saved.capture());
        final var data = world.getPersistentDataContainer().getAdapterContext().newPersistentDataContainer();
        data.readFromBytes(saved.getValue());
        assertEquals(4, data.get(Mobs.LEVEL.key(), PersistentDataType.INTEGER));
    }

    @Test
    @DisplayName("only a mob that an earlier start of the server spawned is left over")
    void leftOver() {
        mobs.register(dungeons, List.of(king));
        assertFalse(mobs.isLeftOver(entity));
        assertFalse(mobs.isSpawnedHere(entity));

        mobs.spawn("king", at, 1);
        assertTrue(mobs.isSpawnedHere(entity));

        assertFalse(mobs.isLeftOver(entity));
        assertTrue(new Mobs(core, () -> Optional.of(anima)).isLeftOver(entity));
    }
}
