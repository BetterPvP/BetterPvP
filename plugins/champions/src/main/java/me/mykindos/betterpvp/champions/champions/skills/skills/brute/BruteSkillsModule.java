package me.mykindos.betterpvp.champions.champions.skills.skills.brute;

import dagger.Binds;
import dagger.Module;
import dagger.multibindings.IntoSet;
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

/**
 * Every brute skill. A skill that is not bound here is never loaded.
 */
@Module
public interface BruteSkillsModule {

    @Binds @IntoSet Skill seismicSlam(SeismicSlam skill);
    @Binds @IntoSet Skill skullsplitter(Skullsplitter skill);
    @Binds @IntoSet Skill takedown(Takedown skill);
    @Binds @IntoSet Skill threateningShout(ThreateningShout skill);
    @Binds @IntoSet Skill adrenaline(Adrenaline skill);
    @Binds @IntoSet Skill bloodlust(Bloodlust skill);
    @Binds @IntoSet Skill colossus(Colossus skill);
    @Binds @IntoSet Skill cripplingBlow(CripplingBlow skill);
    @Binds @IntoSet Skill fortify(Fortify skill);
    @Binds @IntoSet Skill intimidation(Intimidation skill);
    @Binds @IntoSet Skill overwhelm(Overwhelm skill);
    @Binds @IntoSet Skill stampede(Stampede skill);
    @Binds @IntoSet Skill battleTaunt(BattleTaunt skill);
    @Binds @IntoSet Skill fleshHook(FleshHook skill);
    @Binds @IntoSet Skill whirlwindSword(WhirlwindSword skill);

}
