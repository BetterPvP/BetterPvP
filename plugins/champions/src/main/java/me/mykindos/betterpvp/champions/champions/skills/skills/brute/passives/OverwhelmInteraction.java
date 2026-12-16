package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;

/**
 * Overwhelm: a melee hit on a target with a smaller share of health left than the brute deals bonus damage for the
 * difference, up to a cap. Runs on damage dealt at {@code HIGH}, where its listener ran. The bonus and its cap go
 * through the stat lookup.
 */
@Singleton
public class OverwhelmInteraction extends SkillInteraction<Overwhelm> {

    @Inject
    OverwhelmInteraction(Overwhelm skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            overwhelm(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void overwhelm(Player player, int level, DamageEvent event) {
        if (!event.isDamageeLiving() || event.getLivingDamagee() == null) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;

        final double difference = UtilPlayer.getHealthPercentage(player)
                - UtilPlayer.getHealthPercentage(event.getLivingDamagee());
        if (difference > 0) {
            final double bonus = Math.min(difference * skill.stat(player, SkillStat.DAMAGE, skill.getBonusDamage(level)),
                    skill.stat(player, SkillStat.DAMAGE, skill.getMaxDamage(level)));
            event.addModifier(new SkillDamageModifier.Flat(skill, bonus));
        }
    }
}
