package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MELEE;

/**
 * Cleave: an axe hit also hits the enemies around the target for part of its damage. Runs on damage dealt at
 * {@code NORMAL}, where its listener ran.
 */
@Singleton
public class CleaveInteraction extends SkillInteraction<Cleave> {

    private final DamageEventProcessor damageEventProcessor;

    @Inject
    CleaveInteraction(Cleave skill, SkillLevelService levels, SkillCosts costs,
                      DamageEventProcessor damageEventProcessor) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player damager, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            cleave(damager, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void cleave(Player damager, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (event.getCause() instanceof SkillDamageCause) return; // no skills triggering cleave
        if (!SkillWeapons.isHolding(damager, SkillType.AXE)) return;
        if (event.hasReason(skill.getName())) return; // Don't get stuck in an endless damage loop
        if (UtilEntity.isPlayerSpawned(event.getDamagee())) return;

        int enemiesHit = 0;
        event.getDamagee().getWorld().spawnParticle(Particle.SWEEP_ATTACK, event.getDamagee().getLocation().add(0, 0.5, 0), 1, 0, 0, 0, 0);
        for (var target : UtilEntity.getNearbyEntities(damager, event.getDamagee().getLocation(), skill.getDistance(level), EntityProperty.ENEMY)) {
            if (target.get().equals(event.getDamagee())) continue;
            if (!damager.hasLineOfSight(target.getKey())) continue;
            if (enemiesHit >= skill.getMaxEnemiesHit(level)) continue;

            DamageEvent cde = new DamageEvent(target.getKey(),
                    damager,
                    null,
                    new SkillDamageCause(skill).withCategory(MELEE).withKnockback(true),
                    event.getDamage() * skill.getPercentageOfDamage(level),
                    skill.getName());
            cde.getDurabilityParameters().disableAttackerDurability();
            damageEventProcessor.processDamageEvent(cde);
            enemiesHit++;
        }
    }
}
