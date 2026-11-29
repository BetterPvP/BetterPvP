package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;

import java.util.List;

/**
 * Every global skill. A skill that is not listed here is never loaded.
 */
@Singleton
public final class GlobalSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    GlobalSkills(BreakFall breakFall,
            EnergyPool energyPool,
            FastRecovery fastRecovery,
            LevelField levelField,
            Swim swim,
            Tranquility tranquility) {
        this.skills = List.of(breakFall, energyPool, fastRecovery, levelField, swim, tranquility);
    }

}
