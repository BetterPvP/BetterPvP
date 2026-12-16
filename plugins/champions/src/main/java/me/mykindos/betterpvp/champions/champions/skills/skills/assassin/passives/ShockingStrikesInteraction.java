package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Shocking Strikes: melee hits shock and slow the target. Runs on damage dealt at {@code NORMAL}, where its listener
 * ran.
 */
@Singleton
public class ShockingStrikesInteraction extends SkillInteraction<ShockingStrikes> {

    private final EffectManager effects;

    @Inject
    ShockingStrikesInteraction(ShockingStrikes skill, SkillLevelService levels, SkillCosts costs,
                               EffectManager effects) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player damager, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event == null || !event.isDamageeLiving()
                || !event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return InteractionResult.Success.ADVANCE;
        }

        event.addReason(skill.getName());
        effects.addEffect(event.getLivingDamagee(), damager, EffectTypes.SHOCK, (long) (skill.getDuration(level) * 1000L));
        effects.addEffect(event.getLivingDamagee(), damager, EffectTypes.SLOWNESS, skill.getSlownessStrength(), (long) (skill.getDuration(level) * 1000L));
        return InteractionResult.Success.ADVANCE;
    }
}
