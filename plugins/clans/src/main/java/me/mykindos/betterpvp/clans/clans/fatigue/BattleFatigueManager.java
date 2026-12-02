package me.mykindos.betterpvp.clans.clans.fatigue;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.clans.fatigue.events.PlayerFatigueGainEvent;
import me.mykindos.betterpvp.clans.clans.fatigue.events.PlayerFatigueTierChangeEvent;
import me.mykindos.betterpvp.clans.clans.fatigue.factor.FatigueFactor;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import java.util.Set;
import java.util.UUID;

/**
 * Owns battle-fatigue scoring: it sums the registered {@link FatigueFactor}
 * strategies into a single recklessness gain, applies passive time decay, and
 * resolves the {@link FatigueTier}. It fires events on change and knows nothing
 * about slowness, titles, or the void world — those concerns live elsewhere.
 * <p>
 * State is session-only: entries live in the in-memory map and are evicted once
 * a player has fully recovered or logged off.
 * <p>
 * {@code clans.fatigue.enabled} is the master switch. It is deliberately checked
 * here rather than in each consumer: every downstream behaviour (the respawn
 * hold, the punishments, the lengthened home cast) is driven by the tier this
 * manager resolves, so reporting {@link FatigueTier#FRESH} and never accruing
 * score switches the whole feature off at one point.
 */
@Singleton
@CustomLog
public class BattleFatigueManager extends Manager<String, BattleFatigue> implements Listener {

    private final TypedConfig<BattleFatigueConfig> battleFatigueConfig;

    private final Set<FatigueFactor> factors;

    @Inject
    BattleFatigueManager(Set<FatigueFactor> factors, TypedConfig<BattleFatigueConfig> battleFatigueConfig) {
        this.factors = factors;
        this.battleFatigueConfig = battleFatigueConfig;
    }

    public boolean isEnabled() {
        return battleFatigueConfig.get().isEnabled();
    }

    public BattleFatigue getOrCreate(UUID uuid) {
        return objects.computeIfAbsent(uuid.toString(), key -> new BattleFatigue());
    }

    public FatigueTier getTier(UUID uuid) {
        if (!battleFatigueConfig.get().isEnabled()) {
            return FatigueTier.FRESH;
        }
        return getObject(uuid).map(BattleFatigue::getTier).orElse(FatigueTier.FRESH);
    }

    /**
     * Process a death: evaluate every factor, fold them into a gain, update the
     * score and tier, and fire the appropriate event. Returns the resolved tier
     * so the caller (the listener) can decide whether to trigger the hold.
     * <p>
     * Returns {@link FatigueTier#FRESH} without recording anything while the
     * feature is disabled.
     */
    public FatigueTier recordDeath(Player player, DeathContext context) {
        if (!battleFatigueConfig.get().isEnabled()) {
            return FatigueTier.FRESH;
        }

        final BattleFatigue state = getOrCreate(player.getUniqueId());
        state.pruneOlderThan(battleFatigueConfig.get().getDeathHistoryWindowSeconds() * 1000L);

        final double previousScore = state.getScore();
        final FatigueTier previousTier = state.getTier();

        final double gain = computeGain(state, context);
        state.addScore(gain);
        state.recordDeath(context.toRecord());

        final FatigueTier newTier = resolveTier(state.getScore());
        state.setTier(newTier);

        if (newTier != previousTier) {
            UtilServer.callEvent(new PlayerFatigueTierChangeEvent(player, previousTier, newTier));
        } else {
            UtilServer.callEvent(new PlayerFatigueGainEvent(player, previousScore, state.getScore()));
        }
        return newTier;
    }

    /**
     * Fold every registered factor into a single gain. Fully generic: it asks
     * each {@link FatigueFactor} for its normalized signal and its weight and
     * never names or special-cases a concrete factor. Adding a factor changes
     * nothing here.
     * <p>
     * The bad-vs-reckless line is the <b>synergy multiplier</b>: a merely-bad
     * player spikes ONE axis and gets no multiplier (passive decay erases it);
     * a reckless player lights up several axes at once and the multiplier makes
     * it bite. {@code baseGain} is a per-death floor; the result is capped so a
     * single death can't leap a whole tier. Score is further clamped to
     * {@code [0, 100]} by {@link BattleFatigue#addScore}.
     *
     * @param state   the victim's current fatigue state (history pre-this-death)
     * @param context the death snapshot
     * @return points to add to the fatigue score
     */
    private double computeGain(BattleFatigue state, DeathContext context) {
        double weightedSum = 0.0;
        int activeAxes = 0;

        for (FatigueFactor factor : factors) {
            // Defensive clamp: honor the [0,1] contract even if a factor misbehaves.
            final double signal = Math.max(0.0, Math.min(1.0, factor.evaluate(state, context)));
            weightedSum += factor.getWeight() * signal;
            if (signal >= battleFatigueConfig.get().getSynergyActivationThreshold()) {
                activeAxes++;
            }
        }

        final double synergyMultiplier = 1.0 + battleFatigueConfig.get().getSynergyPerExtraAxis() * Math.max(0, activeAxes - 1);
        final double gain = battleFatigueConfig.get().getBaseGain() + weightedSum * synergyMultiplier;
        return Math.min(gain, battleFatigueConfig.get().getMaxGainPerDeath());
    }

    private FatigueTier resolveTier(double score) {
        if (score >= battleFatigueConfig.get().getThresholdExhausted()) {
            return FatigueTier.EXHAUSTED;
        }
        if (score >= battleFatigueConfig.get().getThresholdWeary()) {
            return FatigueTier.WEARY;
        }
        if (score >= battleFatigueConfig.get().getThresholdWorn()) {
            return FatigueTier.WORN;
        }
        return FatigueTier.FRESH;
    }

    /**
     * Passive recovery. Runs once a second, bleeding the score down and emitting
     * a tier-change event if a player drops back into a calmer band.
     * <p>
     * While disabled this also drains any residual state, so "disabled" always
     * means "nobody is carrying fatigue".
     */
    @UpdateEvent(delay = 1000)
    public void decay() {
        if (!battleFatigueConfig.get().isEnabled()) {
            objects.clear();
            return;
        }

        objects.entrySet().removeIf(entry -> {
            final BattleFatigue state = entry.getValue();
            if (state.isRespawnHold()) {
                return false; // never decay or evict while mid-hold
            }

            if (state.getScore() > 0.0) {
                final FatigueTier before = state.getTier();
                state.addScore(-battleFatigueConfig.get().getDecayPerSecond());
                final FatigueTier after = resolveTier(state.getScore());
                if (after != before) {
                    state.setTier(after);
                    final Player player = Bukkit.getPlayer(UUID.fromString(entry.getKey()));
                    if (player != null) {
                        UtilServer.callEvent(new PlayerFatigueTierChangeEvent(player, before, after));
                    }
                }
            }

            state.pruneOlderThan(battleFatigueConfig.get().getDeathHistoryWindowSeconds() * 1000L);
            return state.isIdle();
        });
    }
}
