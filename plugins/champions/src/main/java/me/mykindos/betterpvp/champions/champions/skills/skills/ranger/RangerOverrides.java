package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.AgilityInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.FleetfootInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.WindBurstInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ClusterBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.DoubleTetherInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.QuickdrawInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.VolleyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.WildfireInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.sword.WindDaggerInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;
import me.mykindos.betterpvp.core.scheduler.TaskScheduler;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.BOMBLETS;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHARGES;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.COOLDOWN_SECONDS_PER_HIT;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DELAY;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.GROWTH_PER_SECOND;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.MAX_GROWTH;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RADIUS_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.SPEED_LEVEL;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.CLUSTER_BOMB;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.DOUBLE_TETHER;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.FLEETFOOT;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.QUICKDRAW;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.TAILWIND;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.TWIN_GALE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.VOLLEY;
import static me.mykindos.betterpvp.champions.champions.skills.skills.ranger.RangerAugments.WILDFIRE;

/**
 * The Ranger's skill-specific behaviour overrides (CLANS-228): Cluster Bomb rewrites Explosive Arrow, Wildfire
 * rewrites Napalm Arrow. The second wave (CLANS-301): Twin Gale and Tailwind give Wind Dagger and Wind Burst charges,
 * Fleetfoot raises Agility's Speed, Quickdraw and Volley rewrite Tri-Shot, and Double Tether rewrites Roped Arrow.
 * Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface RangerOverrides {

    @Provides
    @IntoSet
    static SkillOverride clusterBomb(ExplosiveArrowInteraction explosiveArrow, SkillLevelService levels, SkillCosts costs,
                                     PreparedArrows arrows, Champions champions, DamageEventProcessor damage) {
        return SkillOverride.ofSkill(CLUSTER_BOMB, explosiveArrow.getSkill(),
                tier -> new ClusterBombInteraction(explosiveArrow, levels, costs, arrows, champions, damage,
                        (int) tier.value(BOMBLETS),
                        tier.value(DELAY),
                        tier.value(DAMAGE),
                        tier.value(RADIUS_MULTIPLIER)));
    }

    @Provides
    @IntoSet
    static SkillOverride wildfire(NapalmArrowInteraction napalmArrow, SkillLevelService levels, SkillCosts costs,
                                  PreparedArrows arrows, Champions champions, ChampionsManager manager,
                                  DamageEventProcessor damage) {
        return SkillOverride.ofSkill(WILDFIRE, napalmArrow.getSkill(),
                tier -> new WildfireInteraction(napalmArrow, levels, costs, arrows, champions, manager, damage,
                        tier.value(GROWTH_PER_SECOND),
                        tier.value(MAX_GROWTH)));
    }
    // Second wave (CLANS-301)

    @Provides
    @IntoSet
    static SkillOverride twinGale(WindDaggerInteraction windDagger, SkillCharges charges) {
        return ChargeOverrides.extraCharges(TWIN_GALE, charges, windDagger.getSkill());
    }

    @Provides
    @IntoSet
    static SkillOverride fleetfoot(AgilityInteraction agility, SkillLevelService levels, SkillCosts costs,
                                   EffectManager effects, ActorStateStore state) {
        return SkillOverride.ofSkill(FLEETFOOT, agility.getSkill(),
                tier -> new FleetfootInteraction(agility, levels, costs, effects, state,
                        (int) tier.value(SPEED_LEVEL)));
    }

    @Provides
    @IntoSet
    static SkillOverride tailwind(WindBurstInteraction windBurst, SkillCharges charges) {
        return ChargeOverrides.extraCharges(TAILWIND, charges, windBurst.getSkill());
    }

    @Provides
    @IntoSet
    static SkillOverride quickdraw(TriShotInteraction triShot, SkillLevelService levels, SkillCosts costs,
                                   ActorStateStore state, SkillProjectiles projectiles, DamageEventProcessor damage,
                                   SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill(QUICKDRAW, triShot.getSkill(),
                tier -> new QuickdrawInteraction(triShot, levels, costs, state, projectiles, damage, cooldowns,
                        tier.value(COOLDOWN_SECONDS_PER_HIT)));
    }

    @Provides
    @IntoSet
    static SkillOverride volley(TriShotInteraction triShot, SkillLevelService levels, SkillCosts costs,
                                ActorStateStore state, SkillProjectiles projectiles, DamageEventProcessor damage) {
        return SkillOverride.ofSkill(VOLLEY, triShot.getSkill(),
                tier -> new VolleyInteraction(triShot, levels, costs, state, projectiles, damage));
    }

    /**
     * Roped Arrow is a prepared arrow, which {@link ChargeOverrides#extraCharges} leaves alone: the rewrite pays its
     * charges itself, and the stat gives it the augment's {@code charges} as {@code extraCharges} would.
     */
    @Provides
    @IntoSet
    static SkillOverride doubleTether(RopedArrowInteraction ropedArrow, SkillLevelService levels, SkillCosts costs,
                                      PreparedArrows arrows, TaskScheduler tasks, EffectManager effects,
                                      SkillCharges charges) {
        return SkillOverride.ofSkill(DOUBLE_TETHER, ropedArrow.getSkill(),
                        tier -> new DoubleTetherInteraction(ropedArrow, levels, costs, arrows, tasks, effects, charges))
                .withStats((player, skill, stat, tier) -> stat == SkillStat.CHARGES
                        ? SkillStatModification.flat(tier.value(CHARGES) - 1)
                        : SkillStatModification.NONE);
    }
}
