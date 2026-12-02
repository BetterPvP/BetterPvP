package me.mykindos.betterpvp.champions.champions.skills.interaction;

import me.mykindos.betterpvp.champions.champions.skills.data.ChargeData;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.StaticLazer;
import me.mykindos.betterpvp.champions.champions.skills.types.ChargeSkill;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ExecutionKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Spike (CLANS-225), channel and charge: Static Lazer.
 * <p>
 * The charge lives in the interaction context and the executor ticks it as a {@link InteractionResult.Running}, so
 * the skill keeps no per-player map. What the legacy {@code ChannelSkill} did through Bukkit listeners (cancel on
 * silence, stun, levitation or water) is a check on each tick here.
 */
public class StaticLazerInteraction extends SkillInteraction<StaticLazer> {

    private static final ExecutionKey<ChargeData> CHARGE = ExecutionKey.of("static_lazer_charge");
    private static final long MAX_CHANNEL_MILLIS = 60_000L;

    private final EnergyService energy;
    private final EffectManager effects;

    public StaticLazerInteraction(@NotNull StaticLazer skill, @NotNull SkillChainService chains,
                                  @NotNull CooldownManager cooldowns, @NotNull EnergyService energy,
                                  @NotNull EffectManager effects) {
        super(skill, chains, cooldowns);
        this.energy = energy;
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (onCooldown(player)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.COOLDOWN);
        }
        if (!energy.use(player, skill.getName(), skill.getEnergy(level), true)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.ENERGY);
        }

        // Same as legacy: the cooldown starts now so it can't be re-cast mid-charge, and restarts when it fires
        startCooldown(player, level);
        context.set(CHARGE, new ChargeData((float) skill.getChargePerSecond(level)));
        return new InteractionResult.Running(MAX_CHANNEL_MILLIS);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final ChargeData charge = context.getOrNull(CHARGE);
        if (charge == null || !player.isOnline() || player.isDead()) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CANCELLED);
        }

        if (interrupted(player)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CANCELLED);
        }

        final ChargeSkill.TickBehavior behavior = skill.getTickBehavior(player, charge, level);
        return switch (behavior) {
            case TICK -> {
                charge.tick();
                charge.tickSound(player);
                yield new InteractionResult.Running(MAX_CHANNEL_MILLIS);
            }
            case PAUSE -> new InteractionResult.Running(MAX_CHANNEL_MILLIS);
            case USE -> {
                skill.use(player, charge, level);
                yield InteractionResult.Success.ADVANCE;
            }
        };
    }

    private boolean interrupted(@NotNull Player player) {
        return (!skill.canUseWhileSilenced() && effects.hasEffect(player, EffectTypes.SILENCE))
                || (!skill.canUseWhileStunned() && effects.hasEffect(player, EffectTypes.STUN))
                || (!skill.canUseWhileLevitating() && effects.hasEffect(player, EffectTypes.LEVITATION))
                || (!skill.canUseInLiquid() && Footing.isInWater(player));
    }
}
