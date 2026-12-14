package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.events.EntityProperty;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Holy Light: every half second the mage regenerates, and so do the allies around them, more strongly. The listener
 * looped over every online player in an updater; here it runs on the mage's tick, every tenth one. The radius and
 * duration go through the stat lookup.
 */
@Singleton
public class HolyLightInteraction extends SkillInteraction<HolyLight> {

    private final EffectManager effects;

    @Inject
    HolyLightInteraction(HolyLight skill, SkillLevelService levels, SkillCosts costs, EffectManager effects) {
        super(skill, InteractionInputs.TICK, levels, costs);
        this.effects = effects;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        if (Bukkit.getCurrentTick() % 10 == 0) { // the listener's loop ran every 500 ms
            shine(player, level);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void shine(Player player, int level) {
        final long duration = (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000);
        effects.addEffect(player, player, EffectTypes.REGENERATION, skill.getName(), skill.regenerationStrength, duration, true);
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        for (var target : UtilPlayer.getNearbyPlayers(player, player.getLocation(), radius, EntityProperty.FRIENDLY)) {
            effects.addEffect(target.getKey(), player, EffectTypes.REGENERATION, skill.getName(),
                    skill.allyRegenerationStrength, duration, true);
        }
    }
}
