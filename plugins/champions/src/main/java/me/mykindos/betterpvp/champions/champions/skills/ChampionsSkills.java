package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;

import java.util.List;
import java.util.Set;

/**
 * Every skill and trait Champions loads: those the role, global and trait skill modules bind.
 */
@Singleton
public final class ChampionsSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    ChampionsSkills(Set<Skill> skills) {
        this.skills = List.copyOf(skills);
    }

}
