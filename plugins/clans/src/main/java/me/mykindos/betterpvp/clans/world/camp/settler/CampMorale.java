package me.mykindos.betterpvp.clans.world.camp.settler;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerDeparture;
import me.mykindos.betterpvp.core.world.settler.SettlerLeaveReason;
import me.mykindos.betterpvp.core.world.settler.SettlerState;
import me.mykindos.betterpvp.core.world.settler.morale.MoraleModel;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Set;

/**
 * How a camp's settlers feel. Food and any boosts raise everyone. A profession with nowhere to work and recent
 * dismissals bring them down.
 */
@Singleton
public class CampMorale implements MoraleModel {

    private static final double HOUR_MILLIS = 3_600_000.0;

    private final SettlerConfig config;
    private final Set<FoodSource> food;
    private final Set<MoraleBoost> boosts;

    @Inject
    CampMorale(@NotNull SettlerConfig config, @NotNull Set<FoodSource> food, @NotNull Set<MoraleBoost> boosts) {
        this.config = config;
        this.food = food;
        this.boosts = boosts;
    }

    @Override
    public int morale(@NotNull SiteKey site, @NotNull Settler settler, @NotNull Roster roster, long now) {
        return (int) Math.round(food(site) + boosts.stream().mapToInt(boost -> boost.morale(site)).sum()
                + idle(settler, now) + dismissals(roster, now));
    }

    @Override
    public int leaveBelow() {
        return (int) number("leave-below", -40);
    }

    @Override
    public @NotNull Duration leaveAfter() {
        return Duration.ofMinutes((long) (number("leave-after-hours", 48) * 60));
    }

    /** The best food anything gives, up to the most food can add. */
    private double food(@NotNull SiteKey site) {
        final int best = food.stream().mapToInt(source -> source.morale(site)).max().orElse(0);
        return Math.min(number("food-max", 30), Math.max(0, best));
    }

    /** A settler with a profession and nowhere to work grows restless once it has waited long enough. */
    double idle(@NotNull Settler settler, long now) {
        if (settler.getProfession() == null || settler.getState() != SettlerState.IDLE) {
            return 0;
        }
        final long since = Math.max(settler.getStateSince(), settler.getJoinedAt());
        final double hours = (now - since) / HOUR_MILLIS - number("idle-after-hours", 24);
        if (hours <= 0) {
            return 0;
        }
        return Math.max(number("idle-floor", -30), Math.floor(hours) * number("idle-per-hour", -1));
    }

    /** The morale every settler loses right after a dismissal, before it fades. */
    public int dismissalPenalty() {
        return (int) Math.round(-number("dismissal", -10));
    }

    /** How long a dismissal takes to fade out of everyone's morale. */
    public @NotNull Duration dismissalFade() {
        return Duration.ofMinutes((long) (number("dismissal-hours", 48) * 60));
    }

    /** Every recent dismissal weighs on everyone, less as it fades. */
    double dismissals(@NotNull Roster roster, long now) {
        final double window = dismissalFade().toMillis();
        double total = 0;
        for (SettlerDeparture departure : roster.departedSince((long) (now - window), SettlerLeaveReason.DISMISSED)) {
            total += number("dismissal", -10) * Math.max(0, 1 - (now - departure.getAt()) / window);
        }
        return Math.max(number("dismissal-floor", -30), total);
    }

    private double number(@NotNull String number, double fallback) {
        return config.morale(number, fallback);
    }
}
