package me.mykindos.betterpvp.champions.champions.skills.skills.warlock;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCharges;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodBarrierInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodPactInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.BloodshedInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.CloneInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.MartyrInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.TwinShadeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.ChainOfSoulsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives.SoulBondsInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.BloodSphereInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.CrimsonTideInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.HemorrhageInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.sword.LeechInteraction;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStatModification;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.ALLIES;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CHARGES;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RANGE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockAugments.BLOOD_PACT;
import static me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockAugments.CHAIN_OF_SOULS;
import static me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockAugments.CRIMSON_TIDE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockAugments.HEMORRHAGE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockAugments.MARTYR;
import static me.mykindos.betterpvp.champions.champions.skills.skills.warlock.WarlockAugments.TWIN_SHADE;

/**
 * The Warlock's skill-specific behaviour overrides (CLANS-228): Crimson Tide rewrites Blood Sphere, Blood Pact rewrites
 * Bloodshed. The third wave (CLANS-304): Hemorrhage rewrites Leech, Martyr Blood Barrier, Twin Shade Clone and Chain of
 * Souls Soul Bonds. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface WarlockOverrides {

    @Provides
    @IntoSet
    static SkillOverride crimsonTide(BloodSphereInteraction bloodSphere, SkillLevelService levels, SkillCosts costs,
                                     ActorStateStore state, ClientManager clients) {
        return SkillOverride.ofSkill(CRIMSON_TIDE, bloodSphere.getSkill(),
                tier -> new CrimsonTideInteraction(bloodSphere, levels, costs, state,
                        player -> clients.search().online(player).getGamer().isHoldingRightClick()));
    }

    @Provides
    @IntoSet
    static SkillOverride bloodPact(BloodshedInteraction bloodshed, SkillLevelService levels, SkillCosts costs,
                                   DamageEventProcessor damage) {
        return SkillOverride.ofSkill(BLOOD_PACT, bloodshed.getSkill(),
                tier -> new BloodPactInteraction(bloodshed, levels, costs, damage,
                        tier.value(DAMAGE)));
    }

    // Third wave (CLANS-304)

    @Provides
    @IntoSet
    static SkillOverride hemorrhage(LeechInteraction leech) {
        return SkillOverride.ofSkill(HEMORRHAGE, leech.getSkill(),
                tier -> new HemorrhageInteraction(leech, tier.value(RANGE)));
    }

    @Provides
    @IntoSet
    static SkillOverride martyr(BloodBarrierInteraction barrier) {
        return SkillOverride.ofSkill(MARTYR, barrier.getSkill(), tier -> new MartyrInteraction(barrier));
    }

    @Provides
    @IntoSet
    static SkillOverride twinShade(CloneInteraction clone, SkillCharges charges) {
        return SkillOverride.ofSkill(TWIN_SHADE, clone.getSkill(),
                        tier -> new TwinShadeInteraction(clone, charges,
                                (int) tier.value(CHARGES)))
                // Clone holds one use of its own: the crystal's charges are that and one more
                .withStats((player, skill, stat, tier) -> stat == SkillStat.CHARGES
                        ? SkillStatModification.flat(tier.value(CHARGES) - 1)
                        : SkillStatModification.NONE);
    }

    @Provides
    @IntoSet
    static SkillOverride chainOfSouls(SoulBondsInteraction soulBonds) {
        return SkillOverride.ofSkill(CHAIN_OF_SOULS, soulBonds.getSkill(),
                tier -> new ChainOfSoulsInteraction(soulBonds,
                        (int) tier.value(ALLIES)));
    }
}
