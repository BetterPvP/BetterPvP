package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.interaction.ToggleDrops;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.energy.events.EnergyEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Void, toggled by dropping a weapon. While it is on, every tick costs energy and keeps the mage invisible, slowed
 * and unable to jump, and a hit on them deals less damage and no knockback but drains their energy by part of the
 * damage. The hit is a background interaction on damage taken at {@code HIGHEST}, where its listener ran.
 */
@Singleton
public class VoidInteraction extends MageToggleInteraction<Void> {

    @Inject
    VoidInteraction(Void skill, SkillLevelService levels, SkillCosts costs, EnergyService energy,
                    EffectManager effects, ToggleDrops drops) {
        super(skill, levels, costs, energy, effects, drops);
        addBackground(new Absorb());
    }

    @Override
    protected boolean process(@NotNull Player player, int level) {
        if (skill.due(player, "audio", 1000)) {
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_AMBIENT, 2F, 0.5F);
        }
        if (!energy.use(player, skill.getName(), skill.getEnergy(player, level) / 20, true)) {
            return false;
        }
        effects.addEffect(player, EffectTypes.SLOWNESS, skill.getName(), skill.slownessStrength, 50, true);
        effects.addEffect(player, EffectTypes.INVISIBILITY, skill.getName(), 1, 50, true);
        effects.addEffect(player, EffectTypes.NO_JUMP, skill.getName(), 1, 50, true);
        return true;
    }

    /** A hit on the mage while the void is on. */
    void absorb(Player damagee, int level, DamageEvent event) {
        if (!skill.isActive(damagee)) {
            return;
        }
        final double energyReduced = event.getDamage() * skill.getEnergyReduction(level);
        event.addModifier(new SkillDamageModifier.Flat(skill, -skill.getDamageReduction(level)));
        energy.degenerateEnergy(damagee, energyReduced, EnergyEvent.Cause.USE);
        event.setKnockback(false);
    }

    /** Hits on the mage while the void is on. */
    private final class Absorb extends SkillInteraction<Void> {

        private Absorb() {
            super(VoidInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST,
                    VoidInteraction.this.levels, VoidInteraction.this.costs);
        }

        @Override
        protected boolean firesUseEvent() {
            return false;
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                absorb(player, level, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
