package me.mykindos.betterpvp.champions.champions.skills;

import dagger.Module;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteractionModule;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelModule;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.AssassinModule;
import me.mykindos.betterpvp.champions.champions.skills.skills.brute.BruteModule;
import me.mykindos.betterpvp.champions.champions.skills.skills.global.GlobalInteractions;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightModule;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageModule;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerModule;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockModule;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModule;

/**
 * The skill system: levels, stats and interactions, then each class's skills and the global skills.
 */
@Module(includes = {SkillLevelModule.class, SkillStatModule.class, SkillInteractionModule.class,
        AssassinModule.class, KnightModule.class, BruteModule.class, WarlockModule.class, MageModule.class,
        RangerModule.class, GlobalInteractions.class})
public interface SkillsModule {
}
