package me.mykindos.betterpvp.core.item.impl.cannon.listener;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmo;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonAmmoRegistry;
import me.mykindos.betterpvp.core.item.impl.cannon.ammo.CannonProjectile;
import me.mykindos.betterpvp.core.item.impl.cannon.event.CannonballExplodeEvent;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonProp;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonProperties;
import me.mykindos.betterpvp.core.item.impl.cannon.model.CannonService;
import me.mykindos.betterpvp.core.item.impl.cannon.ride.CannonRideService;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A cannon's shot in the air")
class CannonListenerTest {

    private final CannonService cannons = mock(CannonService.class);
    private final CannonAmmo ammo = mock(CannonAmmo.class);
    private final CannonProp cannon = mock(CannonProp.class);
    private final Entity ball = mock(Entity.class);
    private final Map<UUID, CannonProjectile> flying = new HashMap<>();
    private final List<CannonballExplodeEvent> explosions = new ArrayList<>();
    private CannonListener listener;

    @BeforeEach
    void setUp() {
        MockBukkitGaps.fillBlockPassable();
        final WorldMock world = MockBukkit.mock().addSimpleWorld("world");
        world.getBlockAt(0, 64, 0).setType(Material.STONE);
        final Location wall = new Location(world, 0.5, 64.5, 0.5);
        when(ball.isValid()).thenReturn(true);
        when(ball.getTicksLived()).thenReturn(5);
        when(ball.getWorld()).thenReturn(world);
        when(ball.getLocation()).thenAnswer(call -> wall.clone());
        when(ball.getBoundingBox()).thenReturn(BoundingBox.of(wall, 0.25, 0.25, 0.25));
        when(ball.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(ammo.explodesOnBlockHit()).thenReturn(true);
        when(cannon.getProperties()).thenReturn(CannonProperties.builder().build());
        flying.put(new UUID(0, 1), new CannonProjectile(ball, ammo, null, cannon));
        when(cannons.getProjectiles()).thenReturn(flying);
        when(cannons.projectileOf(ball)).thenAnswer(call -> flying.get(new UUID(0, 1)));
        listener = new CannonListener(mock(Core.class), cannons, mock(CannonAmmoRegistry.class), mock(CannonRideService.class),
                mock(ItemFactory.class), mock(ItemRegistry.class));
        MockBukkit.getMock().getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onExplode(CannonballExplodeEvent event) {
                explosions.add(event);
            }
        }, MockBukkit.createMockPlugin());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("hits a wall once, however long its entity is still there")
    void lands() {
        listener.projectileTicker();
        listener.projectileTicker();

        verify(ammo, times(1)).onImpact(any(), any());
    }

    @Test
    @DisplayName("tells which cannon fired it when it explodes a tick after it hit something")
    void explodes() {
        listener.projectileTicker();
        listener.projectileTicker();
        listener.onExplodeBlocks(new EntityExplodeEvent(ball, ball.getLocation(), new ArrayList<>(), 1, ExplosionResult.DESTROY));

        assertEquals(1, explosions.size());
        assertSame(cannon, explosions.getFirst().getCannon());
    }

    @Test
    @DisplayName("still explodes when its cannon can't break blocks, and leaves them all")
    void sparesBlocks() {
        when(cannon.getProperties()).thenReturn(CannonProperties.builder().breaksBlocks(false).build());
        flying.put(new UUID(0, 1), new CannonProjectile(ball, ammo, null, cannon));
        final List<Block> blocks = new ArrayList<>(List.of(ball.getLocation().getBlock()));
        final EntityExplodeEvent event = new EntityExplodeEvent(ball, ball.getLocation(), blocks, 1, ExplosionResult.DESTROY);

        listener.onExplodeBlocks(event);

        assertFalse(event.isCancelled());
        assertTrue(event.blockList().isEmpty());
    }

    @Test
    @DisplayName("is forgotten once its entity is gone")
    void forgotten() {
        listener.projectileTicker();
        when(ball.isValid()).thenReturn(false);
        listener.projectileTicker();

        assertTrue(flying.isEmpty());
    }
}
