package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.energy.events.RegenerateEnergyEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Fast Recovery: energy regenerates a share faster.
 * <p>
 * This stays a listener: regeneration is core's {@code RegenerateEnergyEvent}, which has no input (like Colossus's
 * velocity). The interaction is bound so the skill counts as ported and has no handler of its own; its passive root
 * never matches an input. It still works in spectator, as the skill allows.
 */
@Singleton
public class FastRecoveryInteraction extends SkillInteraction<FastRecovery> implements Listener {

    @Inject
    FastRecoveryInteraction(FastRecovery skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, InteractionInputs.PASSIVE, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return InteractionResult.Success.ADVANCE;
    }

    @EventHandler
    public void onEnergyRegen(RegenerateEnergyEvent event) {
        final int level = levels.getEffectiveLevel(event.getPlayer(), skill);
        if (level > 0) {
            event.setEnergy(event.getEnergy() * (1.0 + skill.getPercentage(level)));
        }
    }
}
