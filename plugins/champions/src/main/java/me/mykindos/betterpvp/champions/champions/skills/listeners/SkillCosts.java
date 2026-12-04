package me.mykindos.betterpvp.champions.champions.skills.listeners;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.champions.champions.skills.types.ActiveToggledSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.champions.champions.skills.types.PreparedArrowSkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * What a skill use costs in Champions: its energy, then its cooldown, both read through the stat lookup and its
 * floors. Shared by {@link SkillListener} (skills still on listeners) and skills on interactions, so both charge the
 * same way, in the same order, with the same messages.
 */
@Singleton
public class SkillCosts {

    /** How paying went. */
    public enum Outcome {
        /** Paid, and the cooldown has started. */
        PAID,
        /** Paid, and the cooldown starts when the skill ends ({@link CooldownSkill#isDelayedSkill()}). */
        PAID_COOLDOWN_LATER,
        /** Refused: still on cooldown, or not enough energy. Anything already spent stays spent, as it always did. */
        REFUSED
    }

    private final CooldownManager cooldowns;
    private final EnergyService energy;
    private final SkillStatService stats;

    @Inject
    public SkillCosts(CooldownManager cooldowns, EnergyService energy, SkillStatService stats) {
        this.cooldowns = cooldowns;
        this.energy = energy;
        this.stats = stats;
    }

    /**
     * Charge a use of the skill: check the cooldown and spend the energy of an energy skill, then start the cooldown
     * (or leave it for later, for a delayed skill). Informs the player when refused, as the skill asks.
     */
    public @NotNull Outcome pay(@NotNull Player player, @NotNull IChampionsSkill skill, int level) {
        if (skill instanceof EnergySkill && !(skill instanceof ActiveToggledSkill)) {
            final float cost = stats.getEnergy(player, skill, level);
            if (cost > 0) {
                if (skill instanceof CooldownSkill cooldownSkill && onCooldown(player, cooldownSkill)) {
                    return Outcome.REFUSED;
                }
                if (!energy.use(player, skill.getName(), cost, true)) {
                    return Outcome.REFUSED;
                }
            }
        }

        if (skill instanceof CooldownSkill cooldownSkill && !(skill instanceof PreparedArrowSkill)) {
            if (cooldownSkill.isDelayedSkill()) {
                return onCooldown(player, cooldownSkill) ? Outcome.REFUSED : Outcome.PAID_COOLDOWN_LATER;
            }
            return startCooldown(player, cooldownSkill, level) ? Outcome.PAID : Outcome.REFUSED;
        }

        if (skill instanceof PreparedArrowSkill prepareArrowSkill && cooldowns.hasCooldown(player, skill.getName())) {
            if (prepareArrowSkill.showCooldownFinished()) {
                UtilMessage.message(player, "core.prefix.cooldown", "champions.skill.cooldown",
                        skill.getDisplayName().color(NamedTextColor.GREEN),
                        Component.text(String.valueOf(Math.max(0, cooldowns.getAbilityRecharge(player, skill.getName()).getRemaining())), NamedTextColor.GREEN));
            }
            return Outcome.REFUSED;
        }
        return Outcome.PAID;
    }

    /**
     * @return whether the player has the named cooldown, without telling them
     */
    public boolean hasCooldown(@NotNull Player player, @NotNull String name) {
        return cooldowns.hasCooldown(player, name);
    }

    /**
     * @return whether the skill is on cooldown for the player, telling them so if the skill shows its cooldown
     */
    public boolean onCooldown(@NotNull Player player, @NotNull CooldownSkill skill) {
        if (!cooldowns.hasCooldown(player, skill.getName())) {
            return false;
        }
        if (skill.showCooldownFinished()) {
            cooldowns.informCooldown(player, skill.getName());
        }
        return true;
    }

    /**
     * Start the skill's cooldown at {@code level}, with its Champions options: whether it says when it is ready,
     * whether it can be cancelled, when it shows on the action bar, and its priority there.
     *
     * @return false if it was already on cooldown
     */
    public boolean startCooldown(@NotNull Player player, @NotNull CooldownSkill skill, int level) {
        return cooldowns.use(player, skill.getName(), stats.getCooldown(player, skill, level),
                skill.showCooldownFinished(), true, skill.isCancellable(), skill::shouldDisplayActionBar,
                skill.getPriority());
    }
}
