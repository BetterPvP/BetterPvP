package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilSound;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Bloodthirst: enemies nearby below a health threshold glow for the warlock, and running toward one gives them speed.
 * Its listener checked every player once a second; this runs on the tick input and acts every 20th tick, so each
 * warlock is checked at the same pace.
 */
@Singleton
public class BloodthirstInteraction extends SkillInteraction<Bloodthirst> {

    private final EffectManager effects;

    @Inject
    BloodthirstInteraction(Bloodthirst skill, SkillLevelService levels, SkillCosts costs, EffectManager effects) {
        super(skill, InteractionInputs.TICK, levels, costs);
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (Bukkit.getCurrentTick() % 20 == 0) {
            hunt(player, level);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void hunt(@NotNull Player player, int level) {
        for (Player target : UtilPlayer.getNearbyEnemies(player, player.getLocation(), 50)) {
            if (UtilPlayer.getHealthPercentage(target) < skill.getHealthPercent(level)) {
                UtilPlayer.setGlowing(player, target, true);

                // Check if player is running towards target
                double distanceA = player.getLocation().distance(target.getLocation());
                double distanceB = player.getLocation().add(player.getLocation().getDirection()).distance(target.getLocation());
                if (distanceA - distanceB > 0.6) {
                    effects.addEffect(player, player, EffectTypes.SPEED, skill.getSpeedStrength(), 1500);
                    UtilSound.playSound(player.getWorld(), player, Sound.ENTITY_WARDEN_HEARTBEAT, 1, 0.2f);
                    break;
                }
            } else {
                UtilPlayer.setGlowing(player, target, false);
            }
        }
    }
}
