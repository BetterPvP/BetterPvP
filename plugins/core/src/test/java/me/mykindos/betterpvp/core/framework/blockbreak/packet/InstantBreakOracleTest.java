package me.mykindos.betterpvp.core.framework.blockbreak.packet;

import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.framework.blockbreak.resolver.BlockBreakResolver;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Deciding whether a dig breaks a block in one tick")
class InstantBreakOracleTest {

    @BeforeAll
    static void start() {
        MockBukkit.mock();
    }

    @AfterAll
    static void stop() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("standing on dry ground with no effects leaves the speed as it is")
    void noModifiers() {
        assertEquals(1.0, InstantBreakOracle.playerStateMultiplier(player(true, Material.AIR)), 1e-9);
    }

    @Test
    @DisplayName("haste adds a fifth per level and mining fatigue keeps three tenths per level, up to four")
    void hasteAndFatigue() {
        final Player hasted = player(true, Material.AIR);
        when(hasted.getPotionEffect(PotionEffectType.HASTE)).thenReturn(new PotionEffect(PotionEffectType.HASTE, 100, 1));
        assertEquals(1.4, InstantBreakOracle.playerStateMultiplier(hasted), 1e-9);

        final Player tired = player(true, Material.AIR);
        when(tired.getPotionEffect(PotionEffectType.MINING_FATIGUE))
                .thenReturn(new PotionEffect(PotionEffectType.MINING_FATIGUE, 100, 9));
        assertEquals(Math.pow(0.3, 4), InstantBreakOracle.playerStateMultiplier(tired), 1e-12);
    }

    @Test
    @DisplayName("digging in the air or with the head under water is five times slower, and both stack")
    void airAndWater() {
        assertEquals(0.2, InstantBreakOracle.playerStateMultiplier(player(false, Material.AIR)), 1e-9);
        assertEquals(0.2, InstantBreakOracle.playerStateMultiplier(player(true, Material.WATER)), 1e-9);
        assertEquals(0.04, InstantBreakOracle.playerStateMultiplier(player(false, Material.BUBBLE_COLUMN)), 1e-9);
    }

    @Test
    @DisplayName("creative breaks at once, except with a sword, trident, mace or debug stick")
    void creative() {
        final Player creative = player(true, Material.AIR);
        when(creative.getGameMode()).thenReturn(GameMode.CREATIVE);

        assertTrue(InstantBreakOracle.isCreativeInstant(creative, new ItemStack(Material.STONE_PICKAXE)));
        assertTrue(InstantBreakOracle.isCreativeInstant(creative, null));
        assertFalse(InstantBreakOracle.isCreativeInstant(creative, new ItemStack(Material.DIAMOND_SWORD)));
        assertFalse(InstantBreakOracle.isCreativeInstant(creative, new ItemStack(Material.TRIDENT)));
        assertFalse(InstantBreakOracle.isCreativeInstant(player(true, Material.AIR), new ItemStack(Material.STONE_PICKAXE)));
    }

    @Test
    @DisplayName("a verdict is remembered per block and tool, but never for air")
    void verdictCache() {
        final InstantBreakOracle oracle = new InstantBreakOracle(mock(BlockBreakResolver.class),
                mock(SmartBlockFactory.class));

        assertNull(oracle.cached(Material.STONE, Material.IRON_PICKAXE));
        oracle.record(Material.STONE, Material.IRON_PICKAXE, false);
        oracle.record(Material.OAK_LEAVES, Material.SHEARS, true);
        oracle.record(Material.AIR, Material.SHEARS, true);

        assertEquals(Boolean.FALSE, oracle.cached(Material.STONE, Material.IRON_PICKAXE));
        assertEquals(Boolean.TRUE, oracle.cached(Material.OAK_LEAVES, Material.SHEARS));
        assertNull(oracle.cached(Material.STONE, Material.SHEARS));
        assertNull(oracle.cached(Material.AIR, Material.SHEARS));
    }

    /** A survival player with no effects or helmet, whose eyes are in {@code eyeBlock}. */
    private static Player player(boolean onGround, Material eyeBlock) {
        final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.isOnGround()).thenReturn(onGround);
        when(player.getPotionEffect(PotionEffectType.HASTE)).thenReturn(null);
        when(player.getPotionEffect(PotionEffectType.MINING_FATIGUE)).thenReturn(null);
        when(player.getInventory().getHelmet()).thenReturn(null);
        final Location eyes = mock(Location.class, RETURNS_DEEP_STUBS);
        when(eyes.getBlock().getType()).thenReturn(eyeBlock);
        when(player.getEyeLocation()).thenReturn(eyes);
        return player;
    }
}
