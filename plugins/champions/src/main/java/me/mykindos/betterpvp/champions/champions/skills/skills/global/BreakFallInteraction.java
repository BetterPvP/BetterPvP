package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.jetbrains.annotations.NotNull;

/**
 * Break Fall: fall damage is cut by a flat amount, and a fall that would deal no more than that deals none. Runs on
 * damage taken at {@code HIGHEST}, where its listener ran.
 */
@Singleton
public class BreakFallInteraction extends SkillInteraction<BreakFall> {

    @Inject
    BreakFallInteraction(BreakFall skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            breakFall(level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void breakFall(int level, DamageEvent event) {
        if (event.getBukkitCause() != DamageCause.FALL) return;

        final double damageReduction = skill.getDamageReduction(level);
        if (event.getDamage() <= damageReduction) {
            event.setCancelled(true);
        } else {
            event.addModifier(new SkillDamageModifier.Flat(skill, -damageReduction));
        }
    }
}
