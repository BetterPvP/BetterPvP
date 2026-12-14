package me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Whiteout (CLANS-303), the skill-specific override of Blizzard: an enemy who stays in the mage's snow for
 * {@code exposure} seconds (2) is frozen, stunned in place, for {@code stun} seconds (1).
 * <p>
 * "In the snow" means caught by the mage's snowballs without a break of more than {@link #GAP_MILLIS}: Blizzard throws
 * one a tick, so an enemy who stays in its path is caught several times a second, and one who steps out of it starts
 * again. Frozen is the game's stun, as Juggernaut's, which stops them moving. After a freeze the count starts again, so
 * an enemy kept in the snow is frozen once every {@code exposure} seconds, not on every snowball.
 * <p>
 * Everything else, the channel, the energy, the push and the slow, is Blizzard's. Only the player with the crystal in
 * their held sword gets this; everyone else's Blizzard is Blizzard.
 */
public class WhiteoutInteraction extends BlizzardInteraction {

    /** The longest break between snowballs that still counts as staying in the snow. */
    static final long GAP_MILLIS = 500;

    private final EffectManager effects;
    private final LongSupplier clock;
    @Getter
    private final double exposure;
    @Getter
    private final double freeze;
    /** Per enemy caught, per mage: when their stay in the snow began and when the last snowball caught them. */
    private final Map<Pair, Stay> stays = new ConcurrentHashMap<>();

    @AssistedInject
    public WhiteoutInteraction(@Assisted @NotNull BlizzardInteraction blizzard, @NotNull EffectManager effects,
                               @Assisted("exposure") double exposure, @Assisted("freeze") double freeze) {
        this(blizzard, effects, exposure, freeze, System::currentTimeMillis);
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull WhiteoutInteraction create(@NotNull BlizzardInteraction blizzard,
                                            @Assisted("exposure") double exposure, @Assisted("freeze") double freeze);
    }

    WhiteoutInteraction(@NotNull BlizzardInteraction blizzard, @NotNull EffectManager effects, double exposure,
                        double freeze, @NotNull LongSupplier clock) {
        super(blizzard);
        this.effects = effects;
        this.exposure = exposure;
        this.freeze = freeze;
        this.clock = clock;
    }

    @Override
    protected void freeze(@NotNull Player player, @NotNull LivingEntity damagee, int level,
                          @NotNull Vector direction) {
        super.freeze(player, damagee, level, direction);
        final long now = clock.getAsLong();
        stays.values().removeIf(stay -> now - stay.last > GAP_MILLIS);
        final Pair key = new Pair(player.getUniqueId(), damagee.getUniqueId());
        final Stay stay = stays.computeIfAbsent(key, ignored -> new Stay(now));
        stay.last = now;
        if (now - stay.since < exposure * 1000) {
            return;
        }
        stays.remove(key);
        effects.addEffect(damagee, player, EffectTypes.STUN, (long) (freeze * 1000));
        damagee.getWorld().playSound(damagee.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        Particle.SNOWFLAKE.builder().location(damagee.getLocation().add(0, damagee.getHeight() / 2, 0))
                .count(30).offset(0.4, 0.6, 0.4).speed(0.02).receivers(60).spawn();
    }

    /** A mage and an enemy their snow caught. */
    private record Pair(UUID mage, UUID enemy) {
    }

    /** One enemy's stay in one mage's snow. */
    private static final class Stay {

        private final long since;
        private long last;

        private Stay(long since) {
            this.since = since;
            this.last = since;
        }
    }
}
