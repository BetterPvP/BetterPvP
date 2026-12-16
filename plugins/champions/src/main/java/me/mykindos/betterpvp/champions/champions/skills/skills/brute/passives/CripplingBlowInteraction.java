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
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;

/**
 * Crippling Blow: the brute's melee axe hits slow the target and don't knock it back. Runs on damage dealt at
 * {@code HIGHEST}, where its listener ran (it ignored cancelled hits, as the early damage inputs do). The slow's
 * duration goes through the stat lookup.
 */
@Singleton
public class CripplingBlowInteraction extends SkillInteraction<CripplingBlow> {

    private final EffectManager effects;

    @Inject
    CripplingBlowInteraction(CripplingBlow skill, SkillLevelService levels, SkillCosts costs, EffectManager effects) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGHEST, levels, costs);
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            cripple(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void cripple(Player player, int level, DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!SkillWeapons.isHolding(player, SkillType.AXE)) return;

        effects.addEffect(event.getLivingDamagee(), player, EffectTypes.SLOWNESS, skill.getSlownessStrength(),
                (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000));
        event.addReason(skill.getName());
        event.setKnockback(false);
    }
}
