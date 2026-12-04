package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.data.SkillWeapons;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.components.champions.SkillType;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Magma Blade: a sword hit on a burning enemy deals extra damage and puts the fire out. Runs on damage dealt at
 * {@code HIGH}, where its listener ran; the extra damage goes through the stat lookup.
 */
@Singleton
public class MagmaBladeInteraction extends SkillInteraction<MagmaBlade> {

    @Inject
    MagmaBladeInteraction(MagmaBlade skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            sear(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void sear(Player player, int level, DamageEvent event) {
        if (!event.isDamageeLiving()) return;
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (!SkillWeapons.isHolding(player, SkillType.SWORD)) return;

        final LivingEntity ent = event.getLivingDamagee();
        if (ent != null && ent.getFireTicks() > 0) {
            event.addModifier(new SkillDamageModifier.Flat(skill, skill.stat(player, SkillStat.DAMAGE, skill.getDamage(level))));
            ent.setFireTicks(0);
        }
    }
}
