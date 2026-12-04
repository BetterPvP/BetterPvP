package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Whom a Chain jump (CLANS-220) goes to next.
 */
@DisplayName("Chain picks its next target")
class ProjectileChainTest {

    private final World world = mock(World.class);

    @Test
    @DisplayName("the nearest living enemy not hit yet")
    void nearestNotHit() {
        final LivingEntity hit = entity(1);
        final LivingEntity dead = entity(2);
        when(dead.isDead()).thenReturn(true);
        final LivingEntity near = entity(3);
        final LivingEntity far = entity(5);
        final Set<UUID> hits = new HashSet<>(Set.of(hit.getUniqueId()));

        final Location from = new Location(world, 0, 64, 0);
        assertSame(near, ProjectileChain.nearest(from, List.of(far, hit, dead, near), hits));
        hits.add(near.getUniqueId());
        assertSame(far, ProjectileChain.nearest(from, List.of(far, hit, dead, near), hits));
        hits.add(far.getUniqueId());
        assertNull(ProjectileChain.nearest(from, List.of(far, hit, dead, near), hits));
    }

    @Test
    @DisplayName("without Multishot each projectile keeps its own hits; with it, the use's projectiles share one set")
    void sharedHits() {
        final ProjectileModifiers own = ProjectileModifiers.SINGLE;
        org.junit.jupiter.api.Assertions.assertNotSame(own.hitSet(), own.hitSet());
        final ProjectileModifiers shared = own.withSharedHits();
        assertSame(shared.hitSet(), shared.hitSet());
    }

    private LivingEntity entity(double x) {
        final LivingEntity entity = mock(LivingEntity.class);
        final UUID id = UUID.randomUUID();
        when(entity.getUniqueId()).thenReturn(id);
        when(entity.getLocation()).thenReturn(new Location(world, x, 64, 0));
        return entity;
    }
}
