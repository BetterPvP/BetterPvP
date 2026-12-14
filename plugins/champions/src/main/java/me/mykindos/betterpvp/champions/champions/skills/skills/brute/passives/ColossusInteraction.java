package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.CustomEntityVelocityEvent;
import me.mykindos.betterpvp.core.combat.events.VelocityType;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Colossus: knockback the brute takes is cut by a share a level. Other pushes, like a leap, are left alone.
 * <p>
 * This stays a listener: core has no input for velocity (like Bull's Charge's knockback guard). The interaction is
 * bound so the skill counts as ported and has no handler of its own; its passive root never matches an input.
 */
@Singleton
public class ColossusInteraction extends SkillInteraction<Colossus> implements Listener {

    @Inject
    ColossusInteraction(Colossus skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, InteractionInputs.PASSIVE, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return InteractionResult.Success.ADVANCE;
    }

    @EventHandler
    public void onCustomVelocity(CustomEntityVelocityEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getVelocityType() != VelocityType.KNOCKBACK && event.getVelocityType() != VelocityType.KNOCKBACK_CUSTOM) return;

        final int level = levels.getEffectiveLevel(player, skill);
        if (level > 0) {
            event.setVector(event.getVector().multiply(1 - skill.getReduction(level)));
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BELL_USE, 1f, 2f);
            Particle.BLOCK.builder()
                    .location(player.getLocation().clone().add(0, player.getHeight() / 2, 0))
                    .data(Material.CHISELED_STONE_BRICKS.createBlockData())
                    .receivers(32)
                    .count(6)
                    .spawn();
        }
    }
}
