package me.mykindos.betterpvp.clans.clans.fatigue.factor;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.fatigue.BattleFatigue;
import me.mykindos.betterpvp.clans.clans.fatigue.BattleFatigueConfig;
import me.mykindos.betterpvp.clans.clans.fatigue.DeathContext;
import me.mykindos.betterpvp.clans.clans.fatigue.DeathRecord;
import me.mykindos.betterpvp.core.config.TypedConfig;

/**
 * Signals rapid re-queueing into death. Counts deaths in the short window
 * leading up to this one; the magnitude rises super-linearly so the first death
 * barely registers but a burst of them spikes hard.
 */
@Singleton
public class DeathFrequencyFactor implements FatigueFactor {

    private final TypedConfig<BattleFatigueConfig> battleFatigueConfig;

    @Inject
    DeathFrequencyFactor(TypedConfig<BattleFatigueConfig> battleFatigueConfig) {
        this.battleFatigueConfig = battleFatigueConfig;
    }

    @Override
    public String getName() {
        return "frequency";
    }

    @Override
    public double getWeight() {
        return battleFatigueConfig.get().getFrequencyWeight();
    }

    @Override
    public double evaluate(BattleFatigue state, DeathContext context) {
        final long cutoff = context.timestamp() - (battleFatigueConfig.get().getFrequencyWindowSeconds() * 1000L);

        long recent = 0;
        for (DeathRecord record : state.getDeathHistory()) {
            if (record.timestamp() >= cutoff) {
                recent++;
            }
        }

        final double ratio = Math.min(1.0, (double) recent / Math.max(1, battleFatigueConfig.get().getFrequencySaturationDeaths()));
        // Super-linear: a single recent death is cheap, a cluster is punishing.
        return ratio * ratio;
    }
}
