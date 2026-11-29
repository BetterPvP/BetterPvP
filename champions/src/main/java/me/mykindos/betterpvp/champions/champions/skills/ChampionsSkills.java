package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightSkills;

import java.util.ArrayList;
import java.util.List;

/**
 * The skills of every role that Dagger builds.
 */
@Singleton
public final class ChampionsSkills {

    @Getter
    private final List<Skill> skills = new ArrayList<>();

    @Inject
    ChampionsSkills(AssassinSkills assassin, BruteSkills brute, KnightSkills knight) {
        skills.addAll(assassin.getSkills());
        skills.addAll(brute.getSkills());
        skills.addAll(knight.getSkills());
    }

}
