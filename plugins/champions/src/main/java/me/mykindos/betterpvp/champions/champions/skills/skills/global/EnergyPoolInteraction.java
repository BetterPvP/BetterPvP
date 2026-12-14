package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.energy.events.UpdateMaxEnergyEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Energy Pool: raises the player's maximum energy.
 * <p>
 * This stays a listener: the maximum is worked out in core's {@code UpdateMaxEnergyEvent}, which has no input (like
 * Colossus's velocity). The interaction is bound so the skill counts as ported and has no handler of its own; its
 * passive root never matches an input. The skill still asks for the maximum to be worked out again when it is
 * equipped, changed or removed.
 */
@Singleton
public class EnergyPoolInteraction extends SkillInteraction<EnergyPool> implements Listener {

    @Inject
    EnergyPoolInteraction(EnergyPool skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, InteractionInputs.PASSIVE, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        return InteractionResult.Success.ADVANCE;
    }

    @EventHandler
    public void onUpdateMaxEnergy(UpdateMaxEnergyEvent event) {
        final int level = levels.getEffectiveLevel(event.getPlayer(), skill);
        if (level > 0) {
            event.setNewMax(event.getNewMax() + skill.getEnergyIncrease(level));
        }
    }
}
