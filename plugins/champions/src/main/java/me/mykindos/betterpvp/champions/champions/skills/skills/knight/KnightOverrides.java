package me.mykindos.betterpvp.champions.champions.skills.skills.knight;

import dagger.Module;
import dagger.Provides;
import dagger.multibindings.IntoSet;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.charges.SkillCooldowns;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BoomerangInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.BullsChargeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.JuggernautInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.MagneticAxeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.axe.ShieldSmashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Deflection;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.FortitudeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.IronWillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives.Swordsmanship;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.CounterstrikeInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.DefensiveStanceInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.HiltSmashInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.PhalanxInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.RiposteInteraction;
import me.mykindos.betterpvp.champions.champions.skills.skills.knight.sword.ShockwaveInteraction;
import me.mykindos.betterpvp.champions.item.augment.SkillOverride;
import me.mykindos.betterpvp.champions.item.augment.override.ChargeOverrides;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.interaction.state.ActorStateStore;

/**
 * The Knight's skill-specific behaviour overrides (CLANS-220): Juggernaut rewrites Bulls Charge, Boomerang rewrites
 * Magnetic Axe. Second wave (CLANS-300): Shockwave adds a wave to Hilt Smash, Overcharge raises the charge cap of
 * Swordsmanship or Deflection. Third wave (CLANS-305): Counterstrike makes the axe skill ready after a parry, Phalanx
 * guards the allies behind Defensive Stance, Bash stuns enemies Shield Smash knocks into a wall, Iron Will doubles
 * Fortitude's healing at low health. Binding one here is what makes its crystal obtainable (see {@code SkillAugmentRegistry}).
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

    // Third wave (CLANS-305)

    @Provides
    @IntoSet
    static SkillOverride counterstrike(RiposteInteraction riposte, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill("counterstrike", riposte.getSkill(),
                tier -> new CounterstrikeInteraction(riposte, cooldowns));
    }

    @Provides
    @IntoSet
    static SkillOverride phalanx(DefensiveStanceInteraction stance) {
        return SkillOverride.ofSkill("phalanx", stance.getSkill(),
                tier -> new PhalanxInteraction(stance,
                        tier.getAugment().value("damage-reduction", tier.getTier()),
                        tier.getAugment().value("range", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride bash(ShieldSmashInteraction shieldSmash, Champions champions, EffectManager effects) {
        return SkillOverride.ofSkill("bash", shieldSmash.getSkill(),
                tier -> new BashInteraction(shieldSmash, champions, effects,
                        tier.getAugment().value("stun", tier.getTier())));
    }

    @Provides
    @IntoSet
    static SkillOverride ironWill(FortitudeInteraction fortitude) {
        return SkillOverride.ofSkill("iron-will", fortitude.getSkill(),
                tier -> new IronWillInteraction(fortitude,
                        tier.getAugment().value("health-threshold", tier.getTier()),
                        tier.getAugment().value("heal-multiplier", tier.getTier())));
    }
}
