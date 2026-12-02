package me.mykindos.betterpvp.champions.champions.skills;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.global.GlobalSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerSkills;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockSkills;
import me.mykindos.betterpvp.champions.champions.skills.traits.TraitSkills;

import java.util.ArrayList;
import java.util.List;

/**
 * Every skill and trait Champions loads.
 */
@Singleton
public final class ChampionsSkills {

    @Getter
    private final List<Skill> skills = new ArrayList<>();

    @Inject
    ChampionsSkills(AssassinSkills assassin, BruteSkills brute, KnightSkills knight, MageSkills mage,
                    RangerSkills ranger, WarlockSkills warlock, GlobalSkills global, TraitSkills traits) {
        skills.addAll(assassin.getSkills());
        skills.addAll(brute.getSkills());
        skills.addAll(knight.getSkills());
        skills.addAll(mage.getSkills());
        skills.addAll(ranger.getSkills());
        skills.addAll(warlock.getSkills());
        skills.addAll(global.getSkills());
        skills.addAll(traits.getSkills());
    }

}
