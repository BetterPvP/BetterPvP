package me.mykindos.betterpvp.network.protocol;

/**
 * Telling servers and proxies that something they read from Postgres has changed, so they read it again.
 * <ul>
 *     <li>{@link #CONTENT}: published loot tables, quests and conversations.</li>
 *     <li>{@link #TUNING}: published purity, reforge bias and rune slot tuning.</li>
 *     <li>{@link #PACK}: a resource pack release, carrying the {@link #CHANNEL} it was released to.</li>
 * </ul>
 * Each carries a {@link #MARKER} that changes whenever what it names changes. A reader re-reads when the marker
 * differs from the last one it saw. The data itself stays in Postgres.
 * <p>
 * One server watches Postgres and publishes these whenever a marker moves, and again every
 * {@link #REPEAT_INTERVAL_SECONDS} seconds, so a reader that missed one catches up.
 */
public final class ReleaseMessages {

    public static final String CONTENT = "release.content";
    public static final String TUNING = "release.tuning";
    public static final String PACK = "release.pack";

    public static final String MARKER = "marker";
    public static final String CHANNEL = "channel";

    public static final int REPEAT_INTERVAL_SECONDS = 30;

    private ReleaseMessages() {
    }
}
