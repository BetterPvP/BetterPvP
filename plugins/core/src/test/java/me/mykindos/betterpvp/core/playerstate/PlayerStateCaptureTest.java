package me.mykindos.betterpvp.core.playerstate;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Capturing a player reads what they carry, their stats, effects and where they stand; applying puts it all back on
 * them, here or on another server.
 */
@DisplayName("Capturing and applying player state")
class PlayerStateCaptureTest {

    private final EffectManager effects = mock(EffectManager.class);
    private final PlayerStateCapture capture = new PlayerStateCapture(effects);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private WorldMock spawn;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The effect types look Core up when they are first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        spawn = server.addSimpleWorld("spawn");
        player = server.addPlayer();
        player.teleport(new Location(spawn, 4.5, 70, -8.5, 45f, 10f));
        when(effects.getAllEffects(player.getUniqueId())).thenReturn(List.of());
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("capturing reads the inventory, ender chest, stats and position")
    void captures() {
        player.getInventory().setItem(0, new ItemStack(Material.STONE, 10));
        player.getInventory().setItem(39, new ItemStack(Material.IRON_HELMET));
        player.getEnderChest().setItem(3, new ItemStack(Material.GOLD_INGOT, 4));
        player.getInventory().setHeldItemSlot(2);
        player.setHealth(11);
        player.setFoodLevel(15);
        player.setLevel(9);
        player.setGameMode(GameMode.ADVENTURE);

        final PlayerState state = capture.capture(player, 3);

        assertEquals(player.getUniqueId(), state.getPlayerId());
        assertEquals(3, state.getVersion());
        assertEquals(Map.of(0, 10, 39, 1), Map.of(0, state.getInventory().get(0).getAmount(),
                39, state.getInventory().get(39).getAmount()));
        assertEquals(2, state.getInventory().size());
        assertEquals(Material.GOLD_INGOT, state.getEnderChest().get(3).getType());
        assertEquals(2, state.getHeldSlot());
        assertEquals(11, state.getHealth());
        assertEquals(15, state.getFoodLevel());
        assertEquals(9, state.getLevel());
        assertEquals(GameMode.ADVENTURE, state.getGameMode());
        assertEquals(new StoredPosition("spawn", 4.5, 70, -8.5, 45f, 10f), state.getPosition());
    }

    @Test
    @DisplayName("effects travel with their time left, except expired ones and ones bound to this server")
    void capturesEffects() {
        final Effect speed = effect(EffectTypes.SPEED, false, false, 10_000L, 6_000L);
        final Effect bound = effect(EffectTypes.SPEED, false, true, 10_000L, 6_000L);
        final Effect expired = effect(EffectTypes.SLOWNESS, true, false, 10_000L, 0L);
        final Effect forever = effect(EffectTypes.STRENGTH, false, false, -1L, 0L);
        when(forever.isPermanent()).thenReturn(true);
        when(effects.getAllEffects(player.getUniqueId())).thenReturn(List.of(speed, bound, expired, forever));

        final List<StoredEffect> stored = capture.capture(player, 1).getEffects();

        assertEquals(2, stored.size());
        assertEquals(new StoredEffect(EffectTypes.SPEED.getName(), "test", 2, 6_000L, false, true), stored.get(0));
        assertEquals(EffectTypes.STRENGTH.getName(), stored.get(1).getType());
        assertTrue(stored.get(1).getLength() < 0, "an effect that never runs out stays that way");
        assertTrue(stored.get(1).isPermanent());
    }

    @Test
    @DisplayName("applying replaces what the player carries and restores their stats and position")
    void applies() {
        final WorldMock camp = server.addSimpleWorld("camp");
        player.getInventory().setItem(8, new ItemStack(Material.DIRT));
        final PlayerState state = PlayerState.builder()
                .playerId(player.getUniqueId())
                .inventory(Map.of(1, new ItemStack(Material.BREAD, 6), 200, new ItemStack(Material.DIAMOND)))
                .enderChest(Map.of(0, new ItemStack(Material.EMERALD)))
                .effects(List.of())
                .health(14)
                .foodLevel(12)
                .saturation(3f)
                .exhaustion(1f)
                .level(4)
                .exp(0.5f)
                .gameMode(GameMode.SURVIVAL)
                .heldSlot(1)
                .position(new StoredPosition("camp", 1, 80, 2, 0f, 0f))
                .build();

        capture.apply(player, state);

        assertNull(player.getInventory().getItem(8));
        assertEquals(6, player.getInventory().getItem(1).getAmount());
        assertEquals(Material.EMERALD, player.getEnderChest().getItem(0).getType());
        assertEquals(1, player.getInventory().getHeldItemSlot());
        assertEquals(14, player.getHealth());
        assertEquals(12, player.getFoodLevel());
        assertEquals(4, player.getLevel());
        assertEquals(camp, player.getWorld());
        assertEquals(80, player.getLocation().getBlockY());
        verify(effects).removeAllEffects(player);
    }

    @Test
    @DisplayName("health is capped at the player's max, and an unloaded world leaves them where they are")
    void capsAndStays() {
        final PlayerState state = PlayerState.builder()
                .playerId(player.getUniqueId())
                .inventory(Map.of())
                .enderChest(Map.of())
                .effects(List.of())
                .health(500)
                .gameMode(GameMode.SURVIVAL)
                .position(new StoredPosition("gone", 0, 64, 0, 0f, 0f))
                .build();

        capture.apply(player, state);

        assertEquals(player.getMaxHealth(), player.getHealth());
        assertEquals(spawn, player.getWorld());
    }

    @Test
    @DisplayName("saved effects are given back, and one whose type is unknown is dropped")
    void appliesEffects() {
        final PlayerState state = PlayerState.builder()
                .playerId(player.getUniqueId())
                .inventory(Map.of())
                .enderChest(Map.of())
                .effects(List.of(new StoredEffect(EffectTypes.SPEED.getName(), "Sprint", 2, 4_000L, false, true),
                        new StoredEffect("Removed Effect", "Old", 1, 4_000L, false, true)))
                .health(10)
                .gameMode(GameMode.SURVIVAL)
                .build();

        capture.apply(player, state);

        verify(effects).addEffect(eq(player), isNull(), eq(EffectTypes.SPEED), eq("Sprint"), eq(2), eq(4_000L),
                eq(false), eq(false), eq(true), isNull());
        verify(effects, never()).addEffect(any(), any(), eq((EffectType) null), any(), anyInt(), anyLong(),
                anyBoolean(), anyBoolean(), anyBoolean(), any());
    }

    private static Effect effect(EffectType type, boolean expired, boolean bound, long rawLength, long remaining) {
        final Effect effect = mock(Effect.class);
        when(effect.getEffectType()).thenReturn(type);
        when(effect.getName()).thenReturn("test");
        when(effect.getAmplifier()).thenReturn(2);
        when(effect.hasExpired()).thenReturn(expired);
        when(effect.getRawLength()).thenReturn(rawLength);
        when(effect.getRemainingDuration()).thenReturn(remaining);
        when(effect.isShowParticles()).thenReturn(true);
        if (bound) {
            when(effect.getRemovalPredicate()).thenReturn(entity -> true);
        }
        return effect;
    }
}
