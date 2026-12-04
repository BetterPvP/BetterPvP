package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Ambush (CLANS-220), the skill-specific override of Backstab: hits from the side count as from behind too, because
 * the arc behind the target grows from Backstab's 120° to the augment's arc (135° at tier I, 180° at tier II). Only
 * the player with the augment in their armour gets it; everyone else's Backstab keeps its own arc.
 */
public class AmbushInteraction extends BackstabInteraction {

    private final double arc;

    /**
     * @param arc the whole arc behind the target that counts, in degrees
     */
    public AmbushInteraction(@NotNull Backstab skill, @NotNull SkillLevelService levels, @NotNull SkillCosts costs,
                             double arc) {
        super(skill, levels, costs);
        this.arc = arc;
    }

    public double getArc() {
        return arc;
    }

    @Override
    protected double maxAngle(@NotNull Player damager, int level) {
        return Math.max(BEHIND, arc / 2);
    }
}
