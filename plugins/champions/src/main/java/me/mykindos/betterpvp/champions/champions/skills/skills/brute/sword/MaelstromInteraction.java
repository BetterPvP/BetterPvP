package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Maelstrom (CLANS-220), the skill-specific override of Whirlwind Sword: the whirlwind becomes a {@code channel}
 * second channel. It pulls the enemies around the brute in at once and again every {@code pulse} seconds, each pulse
 * at {@code damage} of the skill's damage, and the brute is slowed while it lasts. Silence, stun, levitation, water
 * or putting the sword away end it early. The cooldown starts on the click, as Whirlwind Sword's does.
 * <p>
 * Each pulse is Whirlwind Sword's own pull ({@link WhirlwindSwordInteraction#whirl}), so radius and damage augments
 * reach it the same way. Only the player with the crystal in their held sword gets this; everyone else's Whirlwind
 * Sword is Whirlwind Sword.
 */
public class MaelstromInteraction extends SkillInteraction<WhirlwindSword> {

    /** Ticks the channel has run. */
    static final ChainKey<Integer> TICKS = ChainKey.ofInt("maelstrom.ticks");

    /** Slowness the brute channels under, refreshed every tick while it lasts. */
    static final int SLOWNESS = 2;

    private final WhirlwindSwordInteraction whirlwind;
    private final EffectManager effects;
    @Getter
    private final double channelSeconds;
    @Getter
    private final double pulseSeconds;
    @Getter
    private final double damageShare;

    public MaelstromInteraction(@NotNull WhirlwindSwordInteraction whirlwind, @NotNull SkillLevelService levels,
                                @NotNull SkillCosts costs, @NotNull ChannelInterrupts interrupts,
                                @NotNull EffectManager effects, double channelSeconds, double pulseSeconds,
                                double damageShare) {
        super(whirlwind.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.whirlwind = whirlwind;
        this.effects = effects;
        this.channelSeconds = channelSeconds;
        this.pulseSeconds = pulseSeconds;
        this.damageShare = damageShare;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(TICKS, 0);
        slow(player);
        pulse(player, level);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final int ticks = context.getOrDefault(TICKS, 0) + 1;
        context.set(TICKS, ticks);
        if (ticks >= channelTicks() || !skill.isHolding(player)) {
            return InteractionResult.Success.ADVANCE;
        }

        slow(player);
        if (ticks % pulseTicks() == 0) {
            pulse(player, level);
        }
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected void end(@NotNull Player player, int level, @NotNull InteractionContext context,
                       @NotNull InteractionResult result) {
        effects.removeEffect(player, EffectTypes.SLOWNESS, skill.getName());
    }

    /** One pull: the enemies around the brute are pulled in for a share of the damage. */
    void pulse(Player player, int level) {
        whirlwind.whirl(player, level, damageShare);
        whirlwind.createWhirlwind(player, skill.stat(player, SkillStat.RADIUS, skill.getDistance(level)));
    }

    int channelTicks() {
        return (int) Math.round(channelSeconds * 20);
    }

    int pulseTicks() {
        return Math.max(1, (int) Math.round(pulseSeconds * 20));
    }

    private void slow(Player player) {
        effects.addEffect(player, player, EffectTypes.SLOWNESS, skill.getName(), SLOWNESS, 250L, true);
    }
}
