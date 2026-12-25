package me.mykindos.betterpvp.core.framework.statusbar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Health that was just lost stays on the bar for a moment, then runs down to what is left.
 */
class HealthTrailTest {

    private static final double MAX = 40;

    private final HealthTrail trail = new HealthTrail();

    @Test
    void lostHealthStaysForAMomentAndThenRunsDown() {
        assertEquals(1, trail.update(1, MAX, 0));
        assertEquals(1, trail.update(0.5, MAX, 50));
        assertEquals(1, trail.update(0.5, MAX, 400));

        final double shrinking = trail.update(0.5, MAX, 600);
        assertTrue(shrinking > 0.5 && shrinking < 1);
        trail.update(0.5, MAX, 1500);
        assertEquals(0.5, trail.update(0.5, MAX, 2400), 0.01);
    }

    @Test
    void anotherHitHoldsWhatIsLeftOfTheTrail() {
        trail.update(1, MAX, 0);
        trail.update(0.8, MAX, 50);
        trail.update(0.8, MAX, 450);
        final double before = trail.update(0.8, MAX, 500);

        assertEquals(before, trail.update(0.6, MAX, 550));
    }

    @Test
    void healingPastTheTrailEndsIt() {
        trail.update(1, MAX, 0);
        trail.update(0.2, MAX, 50);

        assertEquals(1, trail.update(0.6, MAX, 100), "healing below it leaves it");
        assertEquals(1, trail.update(1, MAX, 150));
        assertEquals(1, trail.update(1, MAX, 1000));
    }

    @Test
    void moreMaxHealthIsNotAHit() {
        trail.update(1, 20, 0);

        assertEquals(0.4, trail.update(0.4, 50, 50));
    }

    @Test
    void healthLostWhileTheBarWasHiddenIsNotShown() {
        trail.update(1, MAX, 0);

        assertEquals(0.5, trail.update(0.5, MAX, 60_000));
    }
}
