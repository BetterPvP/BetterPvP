package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.SeismicSlam;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Skullsplitter;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.Takedown;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.axe.ThreateningShout;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Adrenaline;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Bloodlust;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Colossus;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.CripplingBlow;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Fortify;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Intimidation;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Overwhelm;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives.Stampede;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.BattleTaunt;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.FleshHook;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.sword.WhirlwindSword;

import java.util.List;

/**
 * Every brute skill. A skill that is not listed here is never loaded.
 */
@Singleton
public final class BruteSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    BruteSkills(SeismicSlam seismicSlam,
            Skullsplitter skullsplitter,
            Takedown takedown,
            ThreateningShout threateningShout,
            Adrenaline adrenaline,
            Bloodlust bloodlust,
            Colossus colossus,
            CripplingBlow cripplingBlow,
            Fortify fortify,
            Intimidation intimidation,
            Overwhelm overwhelm,
            Stampede stampede,
            BattleTaunt battleTaunt,
            FleshHook fleshHook,
            WhirlwindSword whirlwindSword) {
        this.skills = List.of(seismicSlam, skullsplitter, takedown, threateningShout, adrenaline, bloodlust, colossus,
                cripplingBlow, fortify, intimidation, overwhelm, stampede, battleTaunt, fleshHook, whirlwindSword);
    }

}
