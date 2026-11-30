package me.mykindos.betterpvp.clans.clans.fatigue.factor;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.fatigue.BattleFatigue;
import me.mykindos.betterpvp.clans.clans.fatigue.BattleFatigueConfig;
import me.mykindos.betterpvp.clans.clans.fatigue.DeathContext;
import me.mykindos.betterpvp.core.config.TypedConfig;

import java.util.UUID;

/**
 * Signals that the player died against another player.
 */
@Singleton
public class PlayerDeathFactor implements FatigueFactor {

    private final TypedConfig<BattleFatigueConfig> battleFatigueConfig;

    @Inject
    PlayerDeathFactor(TypedConfig<BattleFatigueConfig> battleFatigueConfig) {
        this.battleFatigueConfig = battleFatigueConfig;
    }

    @Override
    public String getName() {
        return "playerDeath";
    }

    @Override
    public double getWeight() {
        return battleFatigueConfig.get().getPlayerDeathWeight();
    }

    @Override
    public double evaluate(BattleFatigue state, DeathContext context) {
        final UUID killer = context.killer();
        if (killer == null) {
            return 0.0;
        }

        return 1.0;
    }
}
