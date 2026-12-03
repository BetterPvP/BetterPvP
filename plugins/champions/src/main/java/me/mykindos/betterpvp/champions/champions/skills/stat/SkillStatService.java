package me.mykindos.betterpvp.champions.champions.skills.stat;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.types.CooldownSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergyChannelSkill;
import me.mykindos.betterpvp.champions.champions.skills.types.EnergySkill;
import me.mykindos.betterpvp.core.components.champions.IChampionsSkill;
import me.mykindos.betterpvp.core.config.TypedConfig;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The one place a skill's numbers are modified for a player: the skill works out its own value for its level, and
 * this applies every bound {@link SkillStatModifier} on top, then the stat's floor (see {@link SkillStatFloors}).
 * <p>
 * A value no modifier changes comes back exactly as the skill gave it.
 */
@Singleton
public class SkillStatService {

    private final List<SkillStatModifier> modifiers;
    private final Supplier<SkillStatFloors> floors;

    @Inject
    SkillStatService(Set<SkillStatModifier> modifiers, TypedConfig<SkillStatFloors> floors) {
        this(modifiers, (Supplier<SkillStatFloors>) floors);
    }

    /**
     * @param floors read on every lookup, so a config reload reaches it
     */
    public SkillStatService(Set<SkillStatModifier> modifiers, Supplier<SkillStatFloors> floors) {
        this.modifiers = List.copyOf(modifiers);
        this.floors = floors;
    }

    /**
     * @return a service with no modifiers, which leaves every value as the skill gives it
     */
    public static SkillStatService unmodified() {
        return new SkillStatService(Set.of(), SkillStatFloors::defaults);
    }

    /**
     * @param player the player using the skill, or null for no one, which leaves the value unmodified
     * @param base   the skill's own value for the player's level
     * @return {@code base} with every modifier applied, then the floor
     */
    public double apply(@Nullable Player player, Skill skill, SkillStat stat, double base) {
        final SkillStatModification modification = getModification(player, skill, stat);
        if (modification.isNone()) {
            return base;
        }
        return floors.get().apply(stat, base, modification.applyTo(base));
    }

    /**
     * @return every modifier's change to {@code stat} for {@code player}, combined
     */
    public SkillStatModification getModification(@Nullable Player player, Skill skill, SkillStat stat) {
        if (player == null || modifiers.isEmpty()) {
            return SkillStatModification.NONE;
        }
        SkillStatModification combined = SkillStatModification.NONE;
        for (SkillStatModifier modifier : modifiers) {
            combined = combined.and(modifier.getModification(player, skill, stat));
        }
        return combined;
    }

    /**
     * @return the cooldown of {@code skill} at {@code level} for {@code player}, in seconds
     */
    public double getCooldown(@Nullable Player player, CooldownSkill skill, int level) {
        final double base = skill.getCooldown(level);
        return skill instanceof Skill modifiable ? apply(player, modifiable, SkillStat.COOLDOWN, base) : base;
    }

    /**
     * @return the energy cost of {@code skill} at {@code level} for {@code player}, 0 if it costs no energy
     */
    public float getEnergy(@Nullable Player player, IChampionsSkill skill, int level) {
        final float base;
        if (skill instanceof EnergySkill energySkill) {
            base = energySkill.getEnergy(level);
        } else if (skill instanceof EnergyChannelSkill channelSkill) {
            base = channelSkill.getEnergy(level);
        } else {
            return 0;
        }
        return skill instanceof Skill modifiable ? (float) apply(player, modifiable, SkillStat.ENERGY, base) : base;
    }

}
