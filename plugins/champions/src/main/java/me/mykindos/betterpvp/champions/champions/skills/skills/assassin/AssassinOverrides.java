package me.mykindos.betterpvp.champions.champions.skills.skills.assassin;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.Blink;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.axe.ShadowstepInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.AmbushInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives.Backstab;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.framework.TeleportRules;

/**
 * The Assassin's skill-specific behaviour overrides (CLANS-220): Shadowstep rewrites Blink, Ambush rewrites Backstab.
 */
@Module
public interface AssassinOverrides {

    @Provides
    @IntoSet
    static SkillOverride shadowstep(Blink blink, SkillLevelService levels, SkillCosts costs,
                                    TeleportRules teleportRules) {
        return SkillOverride.ofSkill("shadowstep", blink,
                        tier -> new ShadowstepInteraction(blink, levels, costs, teleportRules))
                .withStats(SkillOverride.StatChange.flat(SkillStat.COOLDOWN, "cooldown-increase"));
    }

    @Provides
    @IntoSet
    static SkillOverride ambush(Backstab backstab, SkillLevelService levels, SkillCosts costs) {
        return SkillOverride.ofSkill("ambush", backstab,
                tier -> new AmbushInteraction(backstab, levels, costs,
                        tier.getAugment().value("arc", tier.getTier())));
    }
}
