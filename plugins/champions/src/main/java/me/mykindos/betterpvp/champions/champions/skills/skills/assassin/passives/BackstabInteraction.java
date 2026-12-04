package me.mykindos.betterpvp.champions.champions.skills.skills.assassin.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.utilities.UtilMath;
import org.bukkit.Effect;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Backstab: melee hits from behind deal extra damage. Runs on damage dealt at {@code NORMAL}, where its listener ran,
 * so its modifier is in place before later listeners read the damage.
 */
@Singleton
public class BackstabInteraction extends SkillInteraction<Backstab> {

    /** Half the arc behind the target that counts as behind, in degrees: a 120° arc. */
    static final double BEHIND = 60;

    @Inject
    BackstabInteraction(Backstab skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
    }

    /**
     * @return the largest angle between the damager's and the target's facing that counts as a hit from behind
     */
    protected double maxAngle(@NotNull Player damager, int level) {
        return BEHIND;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player damager, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event == null || !event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return InteractionResult.Success.ADVANCE;
        }

        if (UtilMath.getAngle(damager.getLocation().getDirection(), event.getDamagee().getLocation().getDirection())
                < maxAngle(damager, level)) {
            event.addModifier(new SkillDamageModifier.Flat(skill, skill.stat(damager, SkillStat.DAMAGE, skill.getDamageModifier(level))));
            damager.getWorld().playSound(event.getDamagee().getLocation().add(0, 1, 0), Sound.ENTITY_PLAYER_HURT, 1f, 2f);
            damager.getWorld().playEffect(event.getDamagee().getLocation().add(0, 1, 0), Effect.DESTROY_BLOCK, Material.REDSTONE_BLOCK.createBlockData());
        }
        return InteractionResult.Success.ADVANCE;
    }
}
