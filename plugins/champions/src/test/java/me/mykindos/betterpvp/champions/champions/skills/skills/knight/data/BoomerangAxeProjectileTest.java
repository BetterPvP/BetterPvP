package me.mykindos.betterpvp.champions.champions.skills.skills.knight.data;

import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.Role;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Boomerang's axe (CLANS-220): out to full range through every enemy, then back, hitting each enemy once each way at
 * the augment's share of the axe's damage.
 */
@DisplayName("Boomerang's axe")
class BoomerangAxeProjectileTest {

    private static final double DAMAGE = 8.0;
    private static final double MULTIPLIER = 0.75;

    private final DamageEventProcessor processor = mock(DamageEventProcessor.class);
    private ServerMock server;
    private PlayerMock knight;
    private PlayerMock enemy;
    private Axe axe;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        knight = server.addPlayer("Knight");
        enemy = server.addPlayer("Enemy");
        final World world = knight.getWorld();
        knight.teleport(new Location(world, 0.5, 120, 0.5, 0, 0));
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn("Magnetic Axe");
        when(skill.getDisplayName()).thenReturn(Component.text("Magnetic Axe"));
        when(skill.getClassType()).thenReturn(Role.KNIGHT);
        axe = new Axe(knight, new Location(world, 0.5, 121, 0.5), skill);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("on the way out an enemy is hit once at the reduced damage, and the axe flies on")
    void outThroughEnemies() {
        final RayTraceResult throughEnemy = new RayTraceResult(new Vector(0.5, 121, 3), enemy, null);
        assertSame(Axe.CollisionResult.CONTINUE, axe.collide(throughEnemy));
        assertSame(Axe.CollisionResult.CONTINUE, axe.collide(throughEnemy));

        final ArgumentCaptor<DamageEvent> hits = ArgumentCaptor.forClass(DamageEvent.class);
        verify(processor, times(1)).processDamageEvent(hits.capture());
        assertSame(enemy, hits.getValue().getDamagee());
        assertEquals(DAMAGE * MULTIPLIER, hits.getValue().getDamage(), 1e-9);
    }

    @Test
    @DisplayName("a block turns it back early")
    void blockTurnsBack() {
        final World world = knight.getWorld();
        final RayTraceResult block = new RayTraceResult(new Vector(0.5, 121, 3),
                world.getBlockAt(0, 121, 3), org.bukkit.block.BlockFace.NORTH);
        world.getBlockAt(0, 121, 3).setType(Material.STONE);
        assertSame(Axe.CollisionResult.IMPACT, axe.collide(block));
    }

    @Test
    @DisplayName("it turns back at full range, and only there")
    void turnsAtFullRange() {
        axe.moveTo(new Vector(0.5, 121, 0.5 + BoomerangAxeProjectile.RANGE - 1));
        axe.tick();
        assertFalse(axe.isImpacted());

        axe.moveTo(new Vector(0.5, 121, 0.5 + BoomerangAxeProjectile.RANGE + 0.1));
        axe.tick();
        assertTrue(axe.isImpacted(), "turned back");
    }

    @Test
    @DisplayName("on the way back each enemy it touches is hit once more, even one it hit on the way out")
    void backThroughEnemies() {
        axe.collide(new RayTraceResult(new Vector(0.5, 121, 3), enemy, null));
        enemy.teleport(new Location(knight.getWorld(), 0.5, 120, 5));
        axe.moveTo(new Vector(0.5, 121, 5));
        axe.impact();

        axe.hitOnTheWayBack();
        axe.hitOnTheWayBack();

        verify(processor, times(2)).processDamageEvent(org.mockito.ArgumentMatchers.any());
    }

    /** The axe, with its flight opened up for the test. */
    private final class Axe extends BoomerangAxeProjectile {

        Axe(PlayerMock caster, Location location, Skill skill) {
            super(caster, 0.4, location, 10_000L, new ItemStack(Material.IRON_AXE), 0, DAMAGE, 30, skill, processor,
                    MULTIPLIER);
        }

        CollisionResult collide(RayTraceResult result) {
            return onCollide(result);
        }

        void moveTo(Vector position) {
            location = position.toLocation(location.getWorld());
            lastLocation = location.clone();
        }

        @Override
        protected boolean canCollideWith(org.bukkit.entity.Entity entity) {
            return entity != caster && entity instanceof org.bukkit.entity.LivingEntity;
        }
    }
}
