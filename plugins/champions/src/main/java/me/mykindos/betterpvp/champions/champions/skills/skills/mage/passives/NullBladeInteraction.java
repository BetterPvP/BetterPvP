package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.energy.events.EnergyEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Null Blade: a melee hit takes energy from the player hit and gives the mage that much. Runs on damage dealt at
 * {@code NORMAL}, where its listener ran.
 */
@Singleton
public class NullBladeInteraction extends SkillInteraction<NullBlade> {

    private final EnergyService energy;

    @Inject
    NullBladeInteraction(NullBlade skill, SkillLevelService levels, SkillCosts costs, EnergyService energy) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_NORMAL, levels, costs);
        this.energy = energy;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            siphon(player, level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void siphon(Player player, int level, DamageEvent event) {
        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) return;
        if (UtilEntity.isPlayerSpawned(event.getDamagee())) return;

        final double siphoned = skill.getSiphonedEnergy(level);
        if (event.getDamagee() instanceof Player target) {
            energy.degenerateEnergy(target, siphoned, EnergyEvent.Cause.CUSTOM);
        }
        energy.regenerateEnergy(player, siphoned, EnergyEvent.Cause.CUSTOM);
    }
}
