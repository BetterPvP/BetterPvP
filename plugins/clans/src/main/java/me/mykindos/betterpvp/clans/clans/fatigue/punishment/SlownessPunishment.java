package me.mykindos.betterpvp.clans.clans.fatigue.punishment;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.clans.clans.fatigue.BattleFatigueConfig;
import me.mykindos.betterpvp.clans.clans.fatigue.FatigueTier;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.entity.Player;

/**
 * Lingering heavy-limbs slowness once the player is back on their feet. The
 * level and duration scale with how exhausted they are, so a Worn player barely
 * notices while an Exhausted one is visibly hobbled for a while.
 */
@Singleton
public class SlownessPunishment implements FatiguePunishment {

    private final TypedConfig<BattleFatigueConfig> battleFatigueConfig;

    private final EffectManager effectManager;

    @Inject
    SlownessPunishment(EffectManager effectManager,
                       TypedConfig<BattleFatigueConfig> battleFatigueConfig) {
        this.effectManager = effectManager;
        this.battleFatigueConfig = battleFatigueConfig;
    }

    @Override
    public boolean appliesTo(FatigueTier tier) {
        return tier.requiresHold();
    }

    @Override
    public void apply(Player player, FatigueTier tier) {
        // WORN -> I, WEARY -> II, EXHAUSTED -> III
        final int level = Math.max(1, tier.ordinal());
        final long durationMillis = (long) (battleFatigueConfig.get().getSlownessSecondsPerTier() * tier.ordinal() * 1000L);
        effectManager.addEffect(player, EffectTypes.SLOWNESS, level, durationMillis);
    }
}
