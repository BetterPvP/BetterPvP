package me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ChannelInterrupts;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.ChainKey;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Maelstrom (CLANS-220), the skill-specific override of Whirlwind Sword: the whirlwind becomes a {@code channel}
 * second channel that runs while the brute holds right click. It pulls the enemies around the brute in at once and
 * again every {@code pulse} seconds, each pulse at {@code damage} of the skill's damage, and the brute is slowed while
 * it lasts. Letting go of right click, silence, stun, levitation, water or putting the sword away end it early. The
 * cooldown starts on the click, as Whirlwind Sword's does.
 * <p>
 * The hold detector can miss a tick of a real hold, so the channel only ends once it has said nothing is held for
 * longer than {@link #HOLD_GAP_MS}, the same tolerance as Crimson Tide's.
 * <p>
 * Each pulse is Whirlwind Sword's own pull ({@link WhirlwindSwordInteraction#whirl}), so radius and damage augments
 * reach it the same way. Only the player with the crystal in their held sword gets this; everyone else's Whirlwind
 * Sword is Whirlwind Sword.
 */
public class MaelstromInteraction extends SkillInteraction<WhirlwindSword> {

    /** Ticks the channel has run. */
    static final ChainKey<Integer> TICKS = ChainKey.ofInt("maelstrom.ticks");

    /** When the brute was last seen holding right click, in milliseconds. */
    static final ChainKey<Long> LAST_HELD = ChainKey.ofLong("maelstrom.last_held");

    /**
     * How long the hold detector may say right click is let go before the channel ends, in milliseconds. A held right
     * click repeats every 4 ticks (200 ms), so this covers it with room to spare.
     */
    static final long HOLD_GAP_MS = 300;

    /** Slowness the brute channels under, refreshed every tick while it lasts. */
    static final int SLOWNESS = 2;

    private final WhirlwindSwordInteraction whirlwind;
    private final EffectManager effects;
    private final Predicate<Player> holdingRightClick;
    private final LongSupplier clock;
    @Getter
    private final double channelSeconds;
    @Getter
    private final double pulseSeconds;
    @Getter
    private final double damageShare;

    @AssistedInject
    public MaelstromInteraction(@Assisted @NotNull WhirlwindSwordInteraction whirlwind,
                                @NotNull SkillLevelService levels, @NotNull SkillCosts costs,
                                @NotNull ChannelInterrupts interrupts, @NotNull EffectManager effects,
                                @NotNull ClientManager clients, @Assisted("channelSeconds") double channelSeconds,
                                @Assisted("pulseSeconds") double pulseSeconds,
                                @Assisted("damageShare") double damageShare) {
        this(whirlwind, levels, costs, interrupts, effects, channelSeconds, pulseSeconds, damageShare,
                player -> clients.search().online(player).getGamer().isHoldingRightClick(), System::currentTimeMillis);
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull MaelstromInteraction create(@NotNull WhirlwindSwordInteraction whirlwind,
                                             @Assisted("channelSeconds") double channelSeconds,
                                             @Assisted("pulseSeconds") double pulseSeconds,
                                             @Assisted("damageShare") double damageShare);
    }

    MaelstromInteraction(@NotNull WhirlwindSwordInteraction whirlwind, @NotNull SkillLevelService levels,
                         @NotNull SkillCosts costs, @NotNull ChannelInterrupts interrupts,
                         @NotNull EffectManager effects, double channelSeconds, double pulseSeconds,
                         double damageShare, @NotNull Predicate<Player> holdingRightClick,
                         @NotNull LongSupplier clock) {
        super(whirlwind.getSkill(), InteractionInputs.RIGHT_CLICK, levels, costs);
        this.whirlwind = whirlwind;
        this.effects = effects;
        this.channelSeconds = channelSeconds;
        this.pulseSeconds = pulseSeconds;
        this.damageShare = damageShare;
        this.holdingRightClick = holdingRightClick;
        this.clock = clock;
        interrupts.of(skill).forEach(this::addSustainCondition);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        context.set(TICKS, 0);
        context.set(LAST_HELD, clock.getAsLong());
        slow(player);
        pulse(player, level);
        return new InteractionResult.Running(Long.MAX_VALUE);
    }

    @Override
    protected @NotNull InteractionResult tick(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final int ticks = context.getOrDefault(TICKS, 0) + 1;
        context.set(TICKS, ticks);
        if (ticks >= channelTicks() || !skill.isHolding(player) || !held(player, context)) {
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

    /**
     * @return whether the brute still holds right click: the detector says so, or it said so less than
     * {@link #HOLD_GAP_MS} ago
     */
    boolean held(@NotNull Player player, @NotNull InteractionContext context) {
        final long now = clock.getAsLong();
        if (holdingRightClick.test(player)) {
            context.set(LAST_HELD, now);
            return true;
        }
        return now - context.getOrDefault(LAST_HELD, now) <= HOLD_GAP_MS;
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
