package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("The shared projectile launch path")
class ProjectileVolleyTest {

    private static final double EPSILON = 1.0E-9;

    @Test
    @DisplayName("a single projectile goes exactly where the caster aims")
    void singleGoesStraight() {
        final Vector aim = new Vector(3, 1, -2);
        final List<Vector> directions = ProjectileVolley.directions(aim, 1, 40);

        assertEquals(1, directions.size());
        assertEquals(0, directions.getFirst().angle(aim), EPSILON);
        assertEquals(1, directions.getFirst().length(), EPSILON);
    }

    @Test
    @DisplayName("a volley spreads evenly over the cone, centre first")
    void volleySpreadsEvenly() {
        final Vector aim = new Vector(0, 0, 1);
        final List<Vector> directions = ProjectileVolley.directions(aim, 3, 30);

        assertEquals(3, directions.size());
        assertEquals(0, Math.toDegrees(directions.get(0).angle(aim)), 1.0E-6);
        assertEquals(15, Math.toDegrees(directions.get(1).angle(aim)), 1.0E-6);
        assertEquals(15, Math.toDegrees(directions.get(2).angle(aim)), 1.0E-6);
        assertEquals(30, Math.toDegrees(directions.get(1).angle(directions.get(2))), 1.0E-6);
        directions.forEach(direction -> assertEquals(1, direction.length(), EPSILON));
        // Side to side: level aim stays level
        directions.forEach(direction -> assertEquals(0, direction.getY(), EPSILON));
    }

    @Test
    @DisplayName("an even volley straddles the aim")
    void evenVolleyStraddlesAim() {
        final Vector aim = new Vector(1, 0, 0);
        final List<Vector> directions = ProjectileVolley.directions(aim, 2, 20);

        assertEquals(10, Math.toDegrees(directions.get(0).angle(aim)), 1.0E-6);
        assertEquals(10, Math.toDegrees(directions.get(1).angle(aim)), 1.0E-6);
        assertEquals(20, Math.toDegrees(directions.get(0).angle(directions.get(1))), 1.0E-6);
    }

    @Test
    @DisplayName("aiming up or down still fans side to side")
    void steepAimFansSideways() {
        final Vector aim = new Vector(0, 1, 1);
        final List<Vector> directions = ProjectileVolley.directions(aim, 3, 40);
        // The side projectiles keep the aim's pitch relative to the caster's own up, so they are mirror images
        assertEquals(directions.get(1).getY(), directions.get(2).getY(), EPSILON);
        assertEquals(-directions.get(1).getX(), directions.get(2).getX(), EPSILON);

        final List<Vector> straightUp = ProjectileVolley.directions(new Vector(0, 1, 0), 3, 40);
        assertEquals(20, Math.toDegrees(straightUp.get(1).angle(new Vector(0, 1, 0))), 1.0E-6);
    }

    @Test
    @DisplayName("a volley needs at least one projectile")
    void countMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> ProjectileVolley.directions(new Vector(1, 0, 0), 0, 0));
        assertThrows(IllegalArgumentException.class, () -> ProjectileModifiers.SINGLE.withCount(0));
    }

    @Test
    @DisplayName("the skill fires once per direction, with the use's modifiers, and launches that fire nothing are left out")
    void firesOncePerDirection() {
        final Player player = mock(Player.class);
        final ProjectileModifiers modifiers = ProjectileModifiers.SINGLE.withCount(3).withSpread(20)
                .withDamageMultiplier(0.5).withPierces(1).withChains(2);
        final List<Vector> seen = new ArrayList<>();
        final List<ProjectileModifiers> carried = new ArrayList<>();

        final List<Integer> fired = ProjectileVolley.fire((caster, level, direction, mods) -> {
            assertSame(player, caster);
            assertEquals(4, level);
            seen.add(direction);
            carried.add(mods);
            return seen.size() == 2 ? null : seen.size();
        }, player, 4, new Vector(0, 0, 1), modifiers);

        assertEquals(3, seen.size());
        assertEquals(List.of(1, 3), fired);
        assertTrue(carried.stream().allMatch(modifiers::equals));
        assertEquals(5, modifiers.damage(10), EPSILON);
    }
}
