package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.charges.ChargesInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.AgilityInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.axe.FleetfootInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ClusterBombInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.DoubleTetherInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.ExplosiveArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.NapalmArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.QuickdrawInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.RopedArrowInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.TriShotInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.VolleyInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow.WildfireInteraction;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.BOMBLETS;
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
    static SkillOverride clusterBomb(ExplosiveArrowInteraction explosiveArrow,
                                     ClusterBombInteraction.Factory clusterBomb) {
        return SkillOverride.ofSkill(CLUSTER_BOMB, explosiveArrow.getSkill(),
                tier -> clusterBomb.create(explosiveArrow, (int) tier.value(BOMBLETS), tier.value(DELAY),
                        tier.value(DAMAGE), tier.value(RADIUS_MULTIPLIER)));
    }

    @Provides
    @IntoSet
    static SkillOverride wildfire(NapalmArrowInteraction napalmArrow, WildfireInteraction.Factory wildfire) {
        return SkillOverride.ofSkill(WILDFIRE, napalmArrow.getSkill(),
                tier -> wildfire.create(napalmArrow, tier.value(GROWTH_PER_SECOND), tier.value(MAX_GROWTH)));
    }
    // Second wave (CLANS-301)

    @Provides
    @IntoSet
    static SkillOverride twinGale(ChargesInteraction.Factory<Skill> charges) {
        return ChargeOverrides.extraCharges(TWIN_GALE, charges);
    }

    @Provides
    @IntoSet
    static SkillOverride fleetfoot(AgilityInteraction agility, FleetfootInteraction.Factory fleetfoot) {
        return SkillOverride.ofSkill(FLEETFOOT, agility.getSkill(),
                tier -> fleetfoot.create(agility, (int) tier.value(SPEED_LEVEL)));
    }

    @Provides
    @IntoSet
    static SkillOverride tailwind(ChargesInteraction.Factory<Skill> charges) {
        return ChargeOverrides.extraCharges(TAILWIND, charges);
    }

    @Provides
    @IntoSet
    static SkillOverride quickdraw(TriShotInteraction triShot, QuickdrawInteraction.Factory quickdraw) {
        return SkillOverride.ofSkill(QUICKDRAW, triShot.getSkill(),
                tier -> quickdraw.create(triShot, tier.value(COOLDOWN_SECONDS_PER_HIT)));
    }

    @Provides
    @IntoSet
    static SkillOverride volley(TriShotInteraction triShot, VolleyInteraction.Factory volley) {
        return SkillOverride.ofSkill(VOLLEY, triShot.getSkill(), tier -> volley.create(triShot));
    }

    /**
     * Roped Arrow is a prepared arrow, which {@link ChargeOverrides#extraCharges} leaves alone: the rewrite pays its
     * charges itself, and the stat gives it the augment's {@code charges} as {@code extraCharges} would.
     */
    @Provides
    @IntoSet
    static SkillOverride doubleTether(RopedArrowInteraction ropedArrow, DoubleTetherInteraction.Factory doubleTether) {
        return SkillOverride.ofSkill(DOUBLE_TETHER, ropedArrow.getSkill(), tier -> doubleTether.create(ropedArrow));
    }
}
