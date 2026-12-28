package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Anima;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobType;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.logging.SubmittedLogs;
import me.mykindos.betterpvp.core.loot.LootTable;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Spawning and finding Golem's mobs by their names")
class MobsTest {

    private final Core core = mock(Core.class);
    private final Plugin dungeons = mock(Plugin.class);
    private final Anima anima = mock(Anima.class);
    private final MobType king = mock(MobType.class);
    private final MobType rat = mock(MobType.class);
    private final Mob spawned = mock(Mob.class);
    private final Mobs mobs = new Mobs(core, () -> Optional.of(anima));
    private final World dungeon = mock(World.class, RETURNS_DEEP_STUBS);
    private final Location at = new Location(dungeon, 1, 70, 2);
    private org.bukkit.entity.Mob entity;

    @BeforeEach
    void setUp() throws IOException {
        final WorldMock world = MockBukkit.mock().addSimpleWorld("dungeon");
        entity = (org.bukkit.entity.Mob) world.spawnEntity(new Location(world, 1, 70, 2), EntityType.HUSK);
        saveOnlyLevels();
        when(king.getKey()).thenReturn(new NamespacedKey("dungeons", "king"));
        when(spawned.getEntity()).thenReturn(entity);
        when(spawned.getType()).thenReturn(king);
        when(anima.spawn(eq(king), any())).thenReturn(Optional.of(spawned));
        when(anima.spawn(eq(king), any(), any())).thenReturn(Optional.of(spawned));
        when(anima.mob(entity)).thenReturn(Optional.of(spawned));
        when(rat.getKey()).thenReturn(new NamespacedKey("golem", "rat"));
        when(anima.spawn(eq(rat), any())).thenReturn(Optional.of(spawned));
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
    @DisplayName("a name without a mob spawns nothing, and the log says so once")
    void missing() {
        try (SubmittedLogs logs = SubmittedLogs.capture()) {
            assertEquals(Optional.empty(), mobs.spawn("king", at, 1));
            assertEquals(Optional.empty(), mobs.spawn("King", at, 1));

            assertEquals(1, logs.startingWith("There is no mob named").size());
        }
    }

    @Test
    @DisplayName("a mob of a file is found by the name of the file in any case")
    void file() {
        when(anima.type("golem:rat")).thenReturn(Optional.of(rat));
        when(spawned.getType()).thenReturn(rat);

        assertEquals(Optional.of(spawned), mobs.spawn("Rat", at, 1));
        verify(anima).spawn(rat, at);
        assertTrue(mobs.is(entity, "RAT"));
    }

    @Test
    @DisplayName("a mob of a file is new to Golem at any level, and has the level and the loot table that it was asked with")
    void fileWithLevelAndLoot() {
        when(anima.type("golem:rat")).thenReturn(Optional.of(rat));
        final LootTable loot = LootTable.builder().id("rat").build();

        try (MockedStatic<JavaPlugin> plugins = mockStatic(JavaPlugin.class)) {
            plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
            mobs.spawn("rat", at, 4, loot);
        }

        verify(anima).spawn(rat, at);
        verify(anima, never()).spawn(any(), any(), any());
        verify(spawned).set(Mobs.LEVEL, 4);
        assertEquals(loot, entity.getMetadata("loot-table").getFirst().value());
    }

    @Test
    @DisplayName("files that Golem's reload adds, changes or removes count from the next spawn")
    void reload() {
        assertEquals(Optional.empty(), mobs.spawn("rat", at, 1));

        when(anima.type("golem:rat")).thenReturn(Optional.of(rat));
        assertEquals(Optional.of(spawned), mobs.spawn("rat", at, 1));

        final MobType changed = mock(MobType.class);
        final Mob other = mock(Mob.class);
        when(other.getEntity()).thenReturn(entity);
        when(anima.type("golem:rat")).thenReturn(Optional.of(changed));
        when(anima.spawn(changed, at)).thenReturn(Optional.of(other));
        assertEquals(Optional.of(other), mobs.spawn("rat", at, 1));

        when(anima.type("golem:rat")).thenReturn(Optional.empty());
        assertEquals(Optional.empty(), mobs.spawn("rat", at, 1));
    }

    @Test
    @DisplayName("the mob of a plugin spawns instead of a file with its name, and the log says so once")
    void pluginBeforeFile() {
        final MobType file = mock(MobType.class);
        when(anima.type("golem:king")).thenReturn(Optional.of(file));
        mobs.register(dungeons, List.of(king));

        try (SubmittedLogs logs = SubmittedLogs.capture()) {
            assertEquals(Optional.of(spawned), mobs.spawn("king", at, 1));
            assertEquals(Optional.of(spawned), mobs.spawn("King", at, 2));

            assertEquals(1, logs.startingWith("There is a mob file").size());
        }
        verify(anima, never()).spawn(eq(file), any());
        verify(anima, never()).spawn(eq(file), any(), any());
    }

    @Test
    @DisplayName("only the mobs of plugins are registered")
    void registered() {
        when(anima.type("golem:rat")).thenReturn(Optional.of(rat));
        mobs.register(dungeons, List.of(king));

        assertTrue(mobs.isRegistered("King"));
        assertFalse(mobs.isRegistered("rat"));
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
    void level() {
        mobs.register(dungeons, List.of(king));

        mobs.spawn("king", at, 4);

        verify(anima).spawn(king, at, new byte[]{4});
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

    /** MockBukkit can't make bytes of data, so those of the data that a mob starts with are only its level here. */
    private void saveOnlyLevels() throws IOException {
        final PersistentDataContainer data = mock(PersistentDataContainer.class);
        final AtomicInteger level = new AtomicInteger();
        when(dungeon.getPersistentDataContainer().getAdapterContext().newPersistentDataContainer()).thenReturn(data);
        doAnswer(set -> {
            level.set(set.getArgument(2));
            return null;
        }).when(data).set(eq(Mobs.LEVEL.key()), eq(PersistentDataType.INTEGER), anyInt());
        when(data.serializeToBytes()).thenAnswer(save -> new byte[]{level.byteValue()});
    }
}
