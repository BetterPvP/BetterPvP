package me.mykindos.betterpvp.champions.champions.skills.skills.knight.passives;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Sacrifice: melee hits the knight deals, and melee hits the knight takes, are both increased. The listener handled
 * both sides of a hit at {@code HIGH}; here the dealt side is this interaction and the taken side a background one,
 * both at {@code HIGH}. Each side adds its own multiplier, as before.
 */
@Singleton
public class SacrificeInteraction extends SkillInteraction<Sacrifice> {

    private final List<SkillInteraction<Sacrifice>> background;

    @Inject
    SacrificeInteraction(Sacrifice skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_DEALT_HIGH, levels, costs);
        this.background = List.of(new Taken());
    }

    @Override
    public @NotNull List<SkillInteraction<Sacrifice>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        increase(level, context.getOrNull(InputMeta.DAMAGE_EVENT));
        return InteractionResult.Success.ADVANCE;
    }

    void increase(int level, DamageEvent event) {
        if (event == null || event.getBukkitCause() != DamageCause.ENTITY_ATTACK) return;
        event.addModifier(new SkillDamageModifier.Multiplier(skill, (1.0 + skill.getPercentage(level))));
    }

    /** The knight takes more from melee hits too. */
    private final class Taken extends SkillInteraction<Sacrifice> {

        private Taken() {
            super(SacrificeInteraction.this.skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGH, SacrificeInteraction.this.levels,
                    SacrificeInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            increase(level, context.getOrNull(InputMeta.DAMAGE_EVENT));
            return InteractionResult.Success.ADVANCE;
        }
    }
}
