package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlastInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.GlacialWallInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrisonInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.MeteorInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride.StatChange;

/**
 * The Mage's skill-specific behaviour overrides (CLANS-220): Meteor rewrites Fire Blast, Glacial Wall rewrites Ice
 * Prison. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface MageOverrides {

    @Provides
    @IntoSet
    static SkillOverride meteor(FireBlastInteraction fireBlast, SkillLevelService levels, SkillCosts costs,
                                Champions champions) {
        return SkillOverride.ofSkill("meteor", fireBlast.getSkill(),
                        tier -> new MeteorInteraction(fireBlast, levels, costs, champions,
                                tier.getAugment().value("range", tier.getTier()),
                                tier.getAugment().value("delay", tier.getTier())))
                .withStats(StatChange.multiplier(SkillStat.RADIUS, "radius-multiplier")
                        .and((player, skill, stat, tier) -> stat == SkillStat.DAMAGE
                                ? SkillStatModification.multiplier(
                                1 + tier.getAugment().value("damage-increase", tier.getTier()))
                                : SkillStatModification.NONE));
    }

    @Provides
    @IntoSet
    static SkillOverride glacialWall(IcePrisonInteraction icePrison) {
        return SkillOverride.ofSkill("glacial-wall", icePrison.getSkill(),
                tier -> new GlacialWallInteraction(icePrison,
                        (int) Math.round(tier.getAugment().value("width", tier.getTier())),
                        (int) Math.round(tier.getAugment().value("height", tier.getTier()))));
    }
}
