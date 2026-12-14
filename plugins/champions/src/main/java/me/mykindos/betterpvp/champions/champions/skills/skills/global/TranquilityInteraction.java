package me.mykindos.betterpvp.champions.champions.skills.skills.global;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Tranquility: a player who has not been hurt for a while regenerates. The listener's loop ran every 250 ms over every
 * online player; this runs on the tick input of players with the skill and acts every fifth tick.
 */
@Singleton
public class TranquilityInteraction extends SkillInteraction<Tranquility> {

    private final ClientManager clients;
    private final EffectManager effects;

    @Inject
    TranquilityInteraction(Tranquility skill, SkillLevelService levels, SkillCosts costs, ClientManager clients,
                           EffectManager effects) {
        super(skill, InteractionInputs.TICK, levels, costs);
        this.clients = clients;
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (Bukkit.getCurrentTick() % 5 == 0) { // the listener's loop ran every 250 ms
            regenerate(player, level);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void regenerate(Player player, int level) {
        final Gamer gamer = clients.search().online(player).getGamer();
        if (UtilTime.elapsed(gamer.getLastDamaged(), (long) skill.getTimeOutOfCombat(level) * 1000)) {
            effects.addEffect(player, EffectTypes.REGENERATION, skill.getRegenerationStrength(), 300L);
        }
    }
}
