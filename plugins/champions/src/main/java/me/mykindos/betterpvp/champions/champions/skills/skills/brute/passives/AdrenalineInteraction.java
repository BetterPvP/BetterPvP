package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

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
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Adrenaline: Speed I below one share of health, Speed II below a smaller one. The listener skill's updater ran every
 * 100 ms over the players it tracked; this runs on the tick input every second tick.
 */
@Singleton
public class AdrenalineInteraction extends SkillInteraction<Adrenaline> {

    private final EffectManager effects;

    @Inject
    AdrenalineInteraction(Adrenaline skill, SkillLevelService levels, SkillCosts costs, EffectManager effects) {
        super(skill, InteractionInputs.TICK, levels, costs);
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (Bukkit.getCurrentTick() % 2 == 0) {
            giveSpeed(player, level);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void giveSpeed(Player player, int level) {
        final double maxHealth = UtilPlayer.getMaxHealth(player);
        if (player.getHealth() <= skill.getSpeedTwoHealth(level) * maxHealth) {
            effects.addEffect(player, player, EffectTypes.SPEED, skill.getName(), 2, 150, true);
        } else if (player.getHealth() <= skill.getSpeedOneHealth(level) * maxHealth) {
            effects.addEffect(player, player, EffectTypes.SPEED, skill.getName(), 1, 150, true);
        } else {
            effects.removeEffect(player, EffectTypes.SPEED, skill.getName());
        }
    }
}
