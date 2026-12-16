package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Impotence: the warlock takes less damage, more for each enemy near them. Runs on damage taken at {@code HIGHEST},
 * where its listener ran. The radius goes through {@link SkillStat#RADIUS}.
 */
@Singleton
public class ImpotenceInteraction extends SkillInteraction<Impotence> {

    @Inject
    ImpotenceInteraction(Impotence skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            reduce(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void reduce(@NotNull Player player, int level, @NotNull DamageEvent event) {
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        int nearbyEnemies = UtilEntity.getNearbyEnemies(player, player.getLocation(), radius).size();

        double damageReduction = 1 - skill.calculateReduction(level, nearbyEnemies);
        event.addModifier(new SkillDamageModifier.Multiplier(skill, damageReduction));

        Location locationToPlayEffect = player.getLocation().add(0, 1, 0);
        player.getWorld().playEffect(locationToPlayEffect, Effect.OXIDISED_COPPER_SCRAPE, 0);
    }
}
