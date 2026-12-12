package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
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

/**
 * Every assassin skill. A skill that is not bound here is never loaded.
 */
@Module
public interface AssassinSkillsModule {

    @Binds @IntoSet Skill blink(Blink skill);
    @Binds @IntoSet Skill flash(Flash skill);
    @Binds @IntoSet Skill leap(Leap skill);
    @Binds @IntoSet Skill markedForDeath(MarkedForDeath skill);
    @Binds @IntoSet Skill silencingArrow(SilencingArrow skill);
    @Binds @IntoSet Skill smokeArrow(SmokeArrow skill);
    @Binds @IntoSet Skill toxicArrow(ToxicArrow skill);
    @Binds @IntoSet Skill backstab(Backstab skill);
    @Binds @IntoSet Skill comboAttack(ComboAttack skill);
    @Binds @IntoSet Skill recall(Recall skill);
    @Binds @IntoSet Skill shockingStrikes(ShockingStrikes skill);
    @Binds @IntoSet Skill silencingStrikes(SilencingStrikes skill);
    @Binds @IntoSet Skill smokeBomb(SmokeBomb skill);
    @Binds @IntoSet Skill viperStrikes(ViperStrikes skill);
    @Binds @IntoSet Skill evade(Evade skill);
    @Binds @IntoSet Skill excessiveForce(ExcessiveForce skill);
    @Binds @IntoSet Skill illusion(Illusion skill);
    @Binds @IntoSet Skill phantomBlade(PhantomBlade skill);
    @Binds @IntoSet Skill sever(Sever skill);
    @Binds @IntoSet Skill slash(Slash skill);

}
