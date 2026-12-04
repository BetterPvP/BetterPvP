package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Precision: the ranger's arrows deal bonus damage. Runs on damage dealt at {@code HIGHEST}, where its listener ran;
 * the bonus goes through the stat lookup.
 */
@Singleton
public class PrecisionInteraction extends SkillInteraction<Precision> {

    @Inject
    PrecisionInteraction(Precision skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGHEST, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            hit(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void hit(@NotNull Player player, int level, @NotNull DamageEvent event) {
        if (event.getProjectile() instanceof Arrow) {
            event.addModifier(new SkillDamageModifier.Flat(skill, skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level))));
        }
    }
}
