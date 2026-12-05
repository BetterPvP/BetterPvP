package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BoomerangInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsChargeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.JuggernautInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.ShockwaveInteraction;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;

/**
 * The Knight's skill-specific behaviour overrides (CLANS-220): Juggernaut rewrites Bulls Charge, Boomerang rewrites
 * Magnetic Axe. Second wave (CLANS-300): Shockwave adds a wave to Hilt Smash, Overcharge raises the charge cap of
 * Swordsmanship or Deflection. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
 */
@Module
public interface KnightOverrides {

    @Provides
    @IntoSet
    static SkillOverride juggernaut(BullsChargeInteraction bullsCharge, SkillLevelService levels, SkillCosts costs,
                                    EffectManager effects, ActorStateStore state, DamageEventProcessor damage) {
        return SkillOverride.ofSkill("juggernaut", bullsCharge.getSkill(),
                tier -> new JuggernautInteraction(bullsCharge, levels, costs, effects, state, damage,
                        tier.getAugment().value("carry", tier.getTier()),
                        tier.getAugment().value("stun", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride boomerang(MagneticAxeInteraction magneticAxe, SkillLevelService levels, SkillCosts costs) {
        return SkillOverride.ofSkill("boomerang", magneticAxe.getSkill(),
                tier -> new BoomerangInteraction(magneticAxe, levels, costs,
                        tier.getAugment().value("damage", tier.getTier())));
    }

    // Second wave (CLANS-300)

    @Provides
    @IntoSet
    static SkillOverride shockwave(HiltSmashInteraction hiltSmash, DamageEventProcessor damage) {
        return SkillOverride.ofSkill("shockwave", hiltSmash.getSkill(),
                tier -> new ShockwaveInteraction(hiltSmash, damage,
                        tier.getAugment().value("radius", tier.getTier()),
                        tier.getAugment().value("damage", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride overcharge(Swordsmanship swordsmanship, Deflection deflection) {
        return ChargeOverrides.raiseChargeCap("overcharge", swordsmanship, deflection);
    }
}
