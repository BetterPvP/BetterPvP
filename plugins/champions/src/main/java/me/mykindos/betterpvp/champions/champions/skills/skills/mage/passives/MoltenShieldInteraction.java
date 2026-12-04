package me.mykindos.betterpvp.champions.champions.skills.skills.mage.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.jetbrains.annotations.NotNull;

/**
 * Molten Shield: the mage takes no damage from fire or lava and never catches fire. The damage is refused on damage
 * taken at {@code HIGHEST}, where its listener ran.
 * <p>
 * Catching fire stays a listener ({@code SkillsFeature} registers it, since this interaction is one): there is no
 * interaction input for an entity combusting.
 */
@Singleton
public class MoltenShieldInteraction extends SkillInteraction<MoltenShield> implements Listener {

    @Inject
    MoltenShieldInteraction(MoltenShield skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST, levels, costs);
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            shield(event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void shield(DamageEvent event) {
        final DamageCause cause = event.getBukkitCause();
        if (cause == DamageCause.LAVA || cause == DamageCause.FIRE || cause == DamageCause.FIRE_TICK) {
            event.cancel("Skill Molten Shield");
        }
    }

    @EventHandler
    public void onCombust(EntityCombustEvent event) {
        if (event.getEntity() instanceof Player player && levels.getEffectiveLevel(player, skill) > 0) {
            event.setCancelled(true);
        }
    }
}
