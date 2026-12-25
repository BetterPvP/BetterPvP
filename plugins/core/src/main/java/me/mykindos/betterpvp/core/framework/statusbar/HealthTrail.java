package me.mykindos.betterpvp.core.framework.statusbar;

/**
 * The health a player just lost, which stays on the bar for a moment and then runs down to what is left.
 */
final class HealthTrail {

    private static final long HOLD_MILLIS = 400;
    private static final double SHARE_LEFT_PER_SECOND = 0.01;

    /** The trail is updated every few ticks while the bar shows, so a longer gap means it was hidden. */
    private static final long GAP_MILLIS = 1000;

    private double shown;
    private double last;
    private double lastMax;
    private long lostAt;
    private long updatedAt;

    /**
     * @param health the share of the bar that is filled now, from 0 to 1
     * @param maxHealth the health of a full bar. A new one moves the share without any health lost
     * @return the share the trail reaches, never less than {@code health}
     */
    double update(double health, double maxHealth, long now) {
        if (maxHealth != lastMax || now - updatedAt > GAP_MILLIS) {
            shown = health;
            last = health;
            lastMax = maxHealth;
        }
        if (health < last) {
            lostAt = now;
        }
        if (health >= shown) {
            shown = health;
        } else if (now - lostAt >= HOLD_MILLIS) {
            shown = health + (shown - health) * Math.pow(SHARE_LEFT_PER_SECOND, (now - updatedAt) / 1000.0);
        }
        last = health;
        updatedAt = now;
        return shown;
    }
}
