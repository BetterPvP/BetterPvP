package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

@DisplayName("Tri-Shot's volley")
class TriShotVolleyTest {

    private static final ProjectileModifiers BASE = ProjectileModifiers.SINGLE.withCount(3);

    /**
     * What Multishot does to a use's modifiers: two more projectiles over a cone, sharing their hits.
     */
    private static ProjectileModifiers multishot(ProjectileModifiers modifiers) {
        return modifiers.withCount(modifiers.count() + 2).withSpread(20).withDamageMultiplier(0.6).withSharedHits();
    }

    @Test
    @DisplayName("without an augment, it throws its tridents one charge at a time, one trident each")
    void plainVolley() {
        final TriShot.Volley volley = TriShotInteraction.volley(BASE, BASE);

        assertEquals(3, volley.getTotal());
        assertEquals(1, volley.getModifiers().count());
        assertSame(volley.getModifiers(), TriShotInteraction.charge(volley));
        assertNull(TriShotInteraction.charge(volley).sharedHits());
    }

    @Test
    @DisplayName("Multishot spreads more tridents in each charge rather than adding charges")
    void multishotMultipliesEachCharge() {
        final TriShot.Volley volley = TriShotInteraction.volley(BASE, multishot(BASE));

        assertEquals(3, volley.getTotal());
        assertEquals(3, volley.getModifiers().count());
        assertEquals(20, volley.getModifiers().spread());
        assertEquals(0.6, volley.getModifiers().damageMultiplier());
    }

    @Test
    @DisplayName("with Multishot, the tridents of a charge share hits but each charge has its own")
    void eachChargeSharesItsOwnHits() {
        final TriShot.Volley volley = TriShotInteraction.volley(BASE, multishot(BASE));

        final ProjectileModifiers first = TriShotInteraction.charge(volley);
        final ProjectileModifiers second = TriShotInteraction.charge(volley);
        assertNotNull(first.sharedHits());
        assertSame(first.sharedHits(), first.hitSet());
        assertNotSame(first.sharedHits(), second.sharedHits());
    }
}
