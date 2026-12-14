package me.mykindos.betterpvp.champions.champions;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.ChampionsSkillManager;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableHandler;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;

/**
 * A wrapper containing frequently used dependencies throughout the champions module
 */
@Singleton
@Getter
public class ChampionsManager {

    private final ClientManager clientManager;
    private final ChampionsSkillManager skills;
    private final RoleManager roles;
    private final BuildManager builds;
    private final CooldownManager cooldowns;
    private final EffectManager effects;
    private final EnergyService energy;
    private final ThrowableHandler throwables;
    private final SkillLevelService skillLevels;
    private final SkillStatService skillStats;

    @Inject
    ChampionsManager(ClientManager clientManager, ChampionsSkillManager skills, RoleManager roles, BuildManager builds,
                            CooldownManager cooldowns, EffectManager effects, EnergyService energy, ThrowableHandler throwables,
                            SkillLevelService skillLevels, SkillStatService skillStats) {
        this.clientManager = clientManager;
        this.skills = skills;
        this.roles = roles;
        this.builds = builds;
        this.cooldowns = cooldowns;
        this.effects = effects;
        this.energy = energy;
        this.throwables = throwables;
        this.skillLevels = skillLevels;
        this.skillStats = skillStats;
    }
}
