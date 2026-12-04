package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ClusterBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.WildfireInteraction;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;

/**
 * The Ranger's skill-specific behaviour overrides (CLANS-228): Cluster Bomb rewrites Explosive Arrow, Wildfire
 * rewrites Napalm Arrow. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface RangerOverrides {

    @Provides
    @IntoSet
    static SkillOverride clusterBomb(ExplosiveArrowInteraction explosiveArrow, SkillLevelService levels, SkillCosts costs,
                                     PreparedArrows arrows, Champions champions, DamageEventProcessor damage) {
        return SkillOverride.ofSkill("cluster-bomb", explosiveArrow.getSkill(),
                tier -> new ClusterBombInteraction(explosiveArrow, levels, costs, arrows, champions, damage,
                        (int) tier.getAugment().value("bomblets", tier.getTier()),
                        tier.getAugment().value("delay", tier.getTier()),
                        tier.getAugment().value("damage", tier.getTier()),
                        tier.getAugment().value("radius-multiplier", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride wildfire(NapalmArrowInteraction napalmArrow, SkillLevelService levels, SkillCosts costs,
                                  PreparedArrows arrows, Champions champions, ChampionsManager manager,
                                  DamageEventProcessor damage) {
        return SkillOverride.ofSkill("wildfire", napalmArrow.getSkill(),
                tier -> new WildfireInteraction(napalmArrow, levels, costs, arrows, champions, manager, damage,
                        tier.getAugment().value("growth-per-second", tier.getTier()),
                        tier.getAugment().value("max-growth", tier.getTier())));
    }
}
