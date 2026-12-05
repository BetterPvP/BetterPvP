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

import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.CARRY;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.DAMAGE_REDUCTION;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.HEALTH_THRESHOLD;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.HEAL_MULTIPLIER;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RADIUS;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.RANGE;
import static me.mykindos.betterpvp.champions.item.augment.AugmentValueKeys.STUN;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.BASH;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.BOOMERANG;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.COUNTERSTRIKE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.IRON_WILL;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.JUGGERNAUT;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.OVERCHARGE;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.PHALANX;
import static me.mykindos.betterpvp.champions.champions.skills.skills.knight.KnightAugments.SHOCKWAVE;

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
        return SkillOverride.ofSkill(JUGGERNAUT, bullsCharge.getSkill(),
                tier -> new JuggernautInteraction(bullsCharge, levels, costs, effects, state, damage,
                        tier.value(CARRY),
                        tier.value(STUN)));
    }

    @Provides
    @IntoSet
    static SkillOverride boomerang(MagneticAxeInteraction magneticAxe, SkillLevelService levels, SkillCosts costs) {
        return SkillOverride.ofSkill(BOOMERANG, magneticAxe.getSkill(),
                tier -> new BoomerangInteraction(magneticAxe, levels, costs,
                        tier.value(DAMAGE)));
    }

    // Second wave (CLANS-300)

    @Provides
    @IntoSet
    static SkillOverride shockwave(HiltSmashInteraction hiltSmash, DamageEventProcessor damage) {
        return SkillOverride.ofSkill(SHOCKWAVE, hiltSmash.getSkill(),
                tier -> new ShockwaveInteraction(hiltSmash, damage,
                        tier.value(RADIUS),
                        tier.value(DAMAGE)));
    }

    @Provides
    @IntoSet
    static SkillOverride overcharge(Swordsmanship swordsmanship, Deflection deflection) {
        return ChargeOverrides.raiseChargeCap(OVERCHARGE, swordsmanship, deflection);
    }

    // Third wave (CLANS-305)

    @Provides
    @IntoSet
    static SkillOverride counterstrike(RiposteInteraction riposte, SkillCooldowns cooldowns) {
        return SkillOverride.ofSkill(COUNTERSTRIKE, riposte.getSkill(),
                tier -> new CounterstrikeInteraction(riposte, cooldowns));
    }

    @Provides
    @IntoSet
    static SkillOverride phalanx(DefensiveStanceInteraction stance) {
        return SkillOverride.ofSkill(PHALANX, stance.getSkill(),
                tier -> new PhalanxInteraction(stance,
                        tier.value(DAMAGE_REDUCTION),
                        tier.value(RANGE)));
    }

    @Provides
    @IntoSet
    static SkillOverride bash(ShieldSmashInteraction shieldSmash, Champions champions, EffectManager effects) {
        return SkillOverride.ofSkill(BASH, shieldSmash.getSkill(),
                tier -> new BashInteraction(shieldSmash, champions, effects,
                        tier.value(STUN)));
    }

    @Provides
    @IntoSet
    static SkillOverride ironWill(FortitudeInteraction fortitude) {
        return SkillOverride.ofSkill(IRON_WILL, fortitude.getSkill(),
                tier -> new IronWillInteraction(fortitude,
                        tier.value(HEALTH_THRESHOLD),
                        tier.value(HEAL_MULTIPLIER)));
    }
}
