package me.mykindos.betterpvp.champions.champions.skills.traits;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.traits.assassin.Blur;
import me.mykindos.betterpvp.champions.champions.skills.traits.knight.Resilience;
import me.mykindos.betterpvp.champions.champions.skills.traits.warlock.SoulHarvest;

import java.util.List;

/**
 * Every role trait. A trait that is not listed here is never loaded.
 */
@Singleton
public final class TraitSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    TraitSkills(Blur blur, Resilience resilience, SoulHarvest soulHarvest) {
        this.skills = List.of(blur, resilience, soulHarvest);
    }

}
