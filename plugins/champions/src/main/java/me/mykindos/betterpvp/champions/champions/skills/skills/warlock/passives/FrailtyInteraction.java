package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Frailty: the warlock's melee hits deal more damage to an enemy below a health threshold, and enemies near them below
 * it wither. The damage was a listener at {@code HIGHEST} and runs on damage dealt there; the wither aura ran once a
 * second over the players with the skill and is now a background interaction on the tick input, acting every 20th
 * tick. The aura's radius goes through {@link SkillStat#RADIUS}.
 */
@Singleton
public class FrailtyInteraction extends SkillInteraction<Frailty> {

    /** The wither aura's radius before modifiers, as the skill always had it. */
    static final double AURA_RADIUS = 5;

    private final EffectManager effects;
    private final List<SkillInteraction<Frailty>> background;

    @Inject
    FrailtyInteraction(Frailty skill, SkillLevelService levels, SkillCosts costs, EffectManager effects) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGHEST, levels, costs);
        this.effects = effects;
        this.background = List.of(new Aura());
    }

    @Override
    public @NotNull List<SkillInteraction<Frailty>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            hit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void hit(@NotNull Player damager, int level, @NotNull DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;

        if (event.getDamagee() instanceof Player damagee && effects.hasEffect(damagee, EffectTypes.IMMUNE)) {
            return;
        }

        final LivingEntity damagee = Objects.requireNonNull(event.getLivingDamagee());
        if (UtilPlayer.getHealthPercentage(damagee) < skill.getHealthPercent(level)) {
            Location locationToPlayEffect = damagee.getLocation().add(0, 1, 0);
            damagee.getWorld().playEffect(locationToPlayEffect, Effect.COPPER_WAX_ON, 0);
            event.addModifier(new SkillDamageModifier.Multiplier(skill, 1 + skill.getDamagePercent(level)));
        }
    }

    void aura(@NotNull Player player, int level) {
        final double radius = skill.stat(player, SkillStat.RADIUS, AURA_RADIUS);
        for (LivingEntity target : UtilEntity.getNearbyEnemies(player, player.getLocation(), radius)) {
            if (UtilPlayer.getHealthPercentage(target) < skill.getHealthPercent(level)) {
                effects.addEffect(target, player, EffectTypes.WITHER, 1, 1500);
            }
        }
    }

    /** Withers the enemies near the warlock below the threshold, once a second. */
    private final class Aura extends SkillInteraction<Frailty> {

        private Aura() {
            super(FrailtyInteraction.this.skill, InteractionInputs.TICK, FrailtyInteraction.this.levels,
                    FrailtyInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            if (Bukkit.getCurrentTick() % 20 == 0) {
                aura(player, level);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
