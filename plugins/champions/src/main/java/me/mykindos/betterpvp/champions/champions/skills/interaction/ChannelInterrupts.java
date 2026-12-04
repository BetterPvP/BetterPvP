package me.mykindos.betterpvp.champions.champions.skills.interaction;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.condition.ConditionResult;
import me.mykindos.betterpvp.core.interaction.condition.InteractionCondition;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.block.Footing;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * What stops a channel once it has started, as sustain conditions: silence, stun and levitation, each unless the skill
 * allows it, and water. {@code ChannelSkill} did this with listeners that removed the player from its maps; here a
 * channel ends as interrupted on the first tick one of them fails. As before, water stops every channel, and only
 * water the player walks into is excused by {@link IChampionsSkill#canUseInLiquid()}.
 */
@Singleton
public class ChannelInterrupts {

    private final BiPredicate<LivingEntity, EffectType> hasEffect;
    private final Predicate<Player> inWater;
    private final Predicate<Player> walkingIntoWater;

    @Inject
    ChannelInterrupts(EffectManager effects) {
        this(effects::hasEffect, Footing::isInWater,
                player -> BlockKinds.isWater(player.getLocation().getBlock()));
    }

    ChannelInterrupts(@NotNull BiPredicate<LivingEntity, EffectType> hasEffect, @NotNull Predicate<Player> inWater,
                      @NotNull Predicate<Player> walkingIntoWater) {
        this.hasEffect = hasEffect;
        this.inWater = inWater;
        this.walkingIntoWater = walkingIntoWater;
    }

    /**
     * @param skill the channelled skill
     * @return the conditions that must keep holding while it channels
     */
    public @NotNull List<InteractionCondition> of(@NotNull IChampionsSkill skill) {
        final List<InteractionCondition> conditions = new ArrayList<>(4);
        if (!skill.canUseWhileSilenced()) {
            conditions.add(without(EffectTypes.SILENCE));
        }
        if (!skill.canUseWhileLevitating()) {
            conditions.add(without(EffectTypes.LEVITATION));
        }
        if (!skill.canUseWhileStunned()) {
            conditions.add(without(EffectTypes.STUN));
        }
        final boolean liquidAllowed = skill.canUseInLiquid();
        conditions.add((actor, context) -> actor.getEntity() instanceof Player player
                && (inWater.test(player) || (!liquidAllowed && walkingIntoWater.test(player)))
                ? ConditionResult.fail() : ConditionResult.success());
        return conditions;
    }

    /**
     * @return whether one of the skill's interrupts holds for the player now: for a skill that keeps running past its
     * channel and only reacts to an interrupt (Vanguard's Might), rather than ending on one
     */
    public boolean interrupted(@NotNull Player player, @NotNull IChampionsSkill skill) {
        return (!skill.canUseWhileSilenced() && hasEffect.test(player, EffectTypes.SILENCE))
                || (!skill.canUseWhileLevitating() && hasEffect.test(player, EffectTypes.LEVITATION))
                || (!skill.canUseWhileStunned() && hasEffect.test(player, EffectTypes.STUN))
                || inWater.test(player)
                || (!skill.canUseInLiquid() && walkingIntoWater.test(player));
    }

    private @NotNull InteractionCondition without(@NotNull EffectType effect) {
        return (actor, context) -> hasEffect.test(actor.getEntity(), effect)
                ? ConditionResult.fail() : ConditionResult.success();
    }
}
