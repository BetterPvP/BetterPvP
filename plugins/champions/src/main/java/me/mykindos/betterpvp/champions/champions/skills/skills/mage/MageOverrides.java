package me.mykindos.betterpvp.champions.champions.skills.skills.mage;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.BallLightningInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.FireBlastInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.GlacialWallInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.IcePrisonInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.LightningOrbInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe.MeteorInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.ArcticArmourInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives.PermafrostInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.BlizzardInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.mage.sword.WhiteoutInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride.StatChange;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE_INCREASE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DELAY;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.EXPOSURE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.HEIGHT;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.HOVER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.LEVELS;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.PULSE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RADIUS;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RADIUS_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RANGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.STUN;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.WIDTH;
import static me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageAugments.BALL_LIGHTNING;
import static me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageAugments.GLACIAL_WALL;
import static me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageAugments.METEOR;
import static me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageAugments.PERMAFROST;
import static me.mykindos.betterpvp.champions.champions.skills.skills.mage.MageAugments.WHITEOUT;

/**
 * The Mage's skill-specific behaviour overrides (CLANS-220): Meteor rewrites Fire Blast, Glacial Wall rewrites Ice
 * Prison. The third wave (CLANS-303): Ball Lightning rewrites Lightning Orb, Permafrost Arctic Armour and Whiteout
 * Blizzard. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface MageOverrides {

    @Provides
    @IntoSet
    static SkillOverride meteor(FireBlastInteraction fireBlast, SkillLevelService levels, SkillCosts costs,
                                Champions champions) {
        return SkillOverride.ofSkill(METEOR, fireBlast.getSkill(),
                        tier -> new MeteorInteraction(fireBlast, levels, costs, champions,
                                tier.value(RANGE),
                                tier.value(DELAY)))
                .withStats(StatChange.multiplier(SkillStat.RADIUS, RADIUS_MULTIPLIER)
                        .and((player, skill, stat, tier) -> stat == SkillStat.DAMAGE
                                ? SkillStatModification.multiplier(
                                1 + tier.value(DAMAGE_INCREASE))
                                : SkillStatModification.NONE));
    }

    @Provides
    @IntoSet
    static SkillOverride glacialWall(IcePrisonInteraction icePrison) {
        return SkillOverride.ofSkill(GLACIAL_WALL, icePrison.getSkill(),
                tier -> new GlacialWallInteraction(icePrison,
                        (int) Math.round(tier.value(WIDTH)),
                        (int) Math.round(tier.value(HEIGHT))));
    }

    // Third wave (CLANS-303)

    @Provides
    @IntoSet
    static SkillOverride ballLightning(LightningOrbInteraction lightningOrb, Champions champions,
                                       DamageEventProcessor damageEvents) {
        return SkillOverride.ofSkill(BALL_LIGHTNING, lightningOrb.getSkill(),
                tier -> new BallLightningInteraction(lightningOrb, champions, damageEvents,
                        tier.value(HOVER),
                        tier.value(PULSE),
                        tier.value(RADIUS),
                        tier.value(DAMAGE)));
    }

    @Provides
    @IntoSet
    static SkillOverride permafrost(ArcticArmourInteraction arcticArmour) {
        return SkillOverride.ofSkill(PERMAFROST, arcticArmour.getSkill(),
                tier -> new PermafrostInteraction(arcticArmour,
                        (int) Math.round(tier.value(LEVELS))));
    }

    @Provides
    @IntoSet
    static SkillOverride whiteout(BlizzardInteraction blizzard, EffectManager effects) {
        return SkillOverride.ofSkill(WHITEOUT, blizzard.getSkill(),
                tier -> new WhiteoutInteraction(blizzard, effects,
                        tier.value(EXPOSURE),
                        tier.value(STUN)));
    }
}
