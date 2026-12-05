package me.mykindos.betterpvp.champions.champions.skills.charges;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillChainProvider;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.cooldowns.Cooldown;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Cooldown hooks any skill interaction can call on one of the player's skills (CLANS-298): take time off its
 * cooldown, reset it, or make it ready. Each works on the skill's cooldown in the cooldown manager, so the action bar
 * and the "recharged" message behave as for a cooldown that ran out, and on a skill with {@link SkillCharges} the
 * cooldown is the recharge of the next charge.
 * <p>
 * A skill is named directly, or as whatever the player has in a slot of their build ({@link #equipped}), such as
 * "your axe skill". A skill that isn't on cooldown is left alone.
 */
@Singleton
public class SkillCooldowns {

    private final CooldownManager cooldowns;
    private final SkillCharges charges;
    private final Provider<SkillChainProvider> chains;

    /**
     * @param chains read lazily: a skill whose interaction calls these hooks is in the chains
     */
    @Inject
    public SkillCooldowns(CooldownManager cooldowns, SkillCharges charges, Provider<SkillChainProvider> chains) {
        this.cooldowns = cooldowns;
        this.charges = charges;
        this.chains = chains;
    }

    /**
     * @return the skill in {@code slot} of the player's active build, such as their axe skill
     */
    public @NotNull Optional<Skill> equipped(@NotNull Player player, @NotNull SkillType slot) {
        return Optional.ofNullable(chains.get().getSkillIn(player, slot));
    }

    /**
     * Takes {@code seconds} off what is left of the skill's cooldown; past zero, it is ready on the next tick.
     */
    public void reduce(@NotNull Player player, @NotNull Skill skill, double seconds) {
        if (seconds > 0) {
            cooldowns.reduceCooldown(player, skill.getName(), seconds);
        }
    }

    /**
     * Takes a share of the skill's whole cooldown off what is left of it: 0.25 takes a quarter of the full cooldown
     * off, and 0.5 halves a cooldown that has just started.
     *
     * @param fraction the share of the full cooldown, from 0 to 1
     */
    public void reduceByFraction(@NotNull Player player, @NotNull Skill skill, double fraction) {
        final Cooldown cooldown = cooldowns.getAbilityRecharge(player, skill.getName());
        if (cooldown != null && fraction > 0) {
            reduce(player, skill, cooldown.getSeconds() / 1000.0 * Math.min(1, fraction));
        }
    }

    /**
     * Ends the skill's cooldown now, telling the player it recharged when the skill says so. On a skill with charges,
     * one charge comes back.
     *
     * @return whether it was on cooldown
     */
    public boolean reset(@NotNull Player player, @NotNull Skill skill) {
        if (!cooldowns.hasCooldown(player, skill.getName())) {
            return false;
        }
        final boolean inform = !(skill instanceof CooldownSkill cooldownSkill) || cooldownSkill.showCooldownFinished();
        cooldowns.removeCooldown(player, skill.getName(), !inform);
        return true;
    }

    /**
     * Makes the skill ready to use, as many times as it can: its cooldown resets, and its charges (from
     * {@link SkillCharges}, or the skill's own, see {@link RefillableCharges}) fill to their maximum.
     */
    public void makeReady(@NotNull Player player, @NotNull Skill skill) {
        charges.refill(player, skill);
        if (chains.get().getOwnBinding(skill) instanceof RefillableCharges own) {
            own.refillCharges(player);
        }
        reset(player, skill);
    }

    /** {@link #reduce} on the skill in {@code slot}, if there is one. */
    public void reduce(@NotNull Player player, @NotNull SkillType slot, double seconds) {
        equipped(player, slot).ifPresent(skill -> reduce(player, skill, seconds));
    }

    /** {@link #reduceByFraction} on the skill in {@code slot}, if there is one. */
    public void reduceByFraction(@NotNull Player player, @NotNull SkillType slot, double fraction) {
        equipped(player, slot).ifPresent(skill -> reduceByFraction(player, skill, fraction));
    }

    /** {@link #reset} on the skill in {@code slot}, if there is one. */
    public boolean reset(@NotNull Player player, @NotNull SkillType slot) {
        return equipped(player, slot).map(skill -> reset(player, skill)).orElse(false);
    }

    /** {@link #makeReady} on the skill in {@code slot}, if there is one. */
    public void makeReady(@NotNull Player player, @NotNull SkillType slot) {
        equipped(player, slot).ifPresent(skill -> makeReady(player, skill));
    }
}
