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
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Viper Strikes: melee hits poison the target. Runs on damage dealt at {@code NORMAL}, where its listener ran.
 */
@Singleton
public class ViperStrikesInteraction extends SkillInteraction<ViperStrikes> {

    private final EffectManager effects;

    @Inject
    ViperStrikesInteraction(ViperStrikes skill, SkillLevelService levels, SkillCosts costs, EffectManager effects) {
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

        effects.addEffect(event.getLivingDamagee(), damager, EffectTypes.POISON, skill.getPoisonStrength(), (long) (skill.getDuration(level) * 1000L));
        event.getDamagee().getWorld().playSound(damager.getLocation(), Sound.ENTITY_SPIDER_HURT, 1f, 2f);
        event.addReason(skill.getName());
        return InteractionResult.Success.ADVANCE;
    }
}
