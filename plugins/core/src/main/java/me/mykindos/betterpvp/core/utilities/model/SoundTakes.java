package me.mykindos.betterpvp.core.utilities.model;

import com.google.common.base.Preconditions;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

/**
 * Several recordings of the same sound. Each play picks one at random, never the one that player heard last.
 */
public final class SoundTakes {

    /** Paying for something, or being paid. */
    public static final SoundTakes COINS = new SoundTakes("ui.coins", 4, 1f);

    private final SoundEffect[] takes;
    private final Map<Player, Integer> last = Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * @param key the sound event in the pack's {@code betterpvp} namespace, whose takes are {@code key.1}, {@code key.2}
     *            and so on
     */
    public SoundTakes(String key, int count, float volume) {
        Preconditions.checkArgument(count > 1, "One take would repeat");
        this.takes = IntStream.rangeClosed(1, count)
                .mapToObj(take -> new SoundEffect("betterpvp", key + "." + take, 1f, volume))
                .toArray(SoundEffect[]::new);
    }

    public void play(Player player) {
        next(player).play(player);
    }

    public void play(Player player, Location location) {
        next(player).play(player, location);
    }

    private SoundEffect next(Player player) {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        return takes[last.compute(player, (key, previous) -> previous == null
                ? random.nextInt(takes.length)
                : (previous + random.nextInt(1, takes.length)) % takes.length)];
    }
}
