package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import org.jetbrains.annotations.NotNull;

/**
 * Builds the skill costs for tests outside its package.
 */
public final class TestSkillCosts {

    private TestSkillCosts() {
    }

    public static @NotNull SkillCosts of(@NotNull CooldownManager cooldowns, @NotNull EnergyService energy,
                                         @NotNull SkillStatService stats) {
        return new SkillCosts(cooldowns, energy, stats);
    }
}
