package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Flash;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Leap;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.MarkedForDeath;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SilencingArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.SmokeArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.bow.ToxicArrow;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ComboAttack;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Recall;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ShockingStrikes;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SilencingStrikes;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.SmokeBomb;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.ViperStrikes;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Evade;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.ExcessiveForce;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Illusion;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.PhantomBlade;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Sever;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.sword.Slash;

import java.util.List;

/**
 * Every assassin skill. A skill that is not listed here is never loaded.
 */
@Singleton
public final class AssassinSkills {

    @Getter
    private final List<Skill> skills;

    @Inject
    AssassinSkills(Blink blink,
            Flash flash,
            Leap leap,
            MarkedForDeath markedForDeath,
            SilencingArrow silencingArrow,
            SmokeArrow smokeArrow,
            ToxicArrow toxicArrow,
            Backstab backstab,
            ComboAttack comboAttack,
            Recall recall,
            ShockingStrikes shockingStrikes,
            SilencingStrikes silencingStrikes,
            SmokeBomb smokeBomb,
            ViperStrikes viperStrikes,
            Evade evade,
            ExcessiveForce excessiveForce,
            Illusion illusion,
            PhantomBlade phantomBlade,
            Sever sever,
            Slash slash) {
        this.skills = List.of(blink, flash, leap, markedForDeath, silencingArrow, smokeArrow, toxicArrow, backstab,
                comboAttack, recall, shockingStrikes, silencingStrikes, smokeBomb, viperStrikes, evade, excessiveForce,
                illusion, phantomBlade, sever, slash);
    }

}
