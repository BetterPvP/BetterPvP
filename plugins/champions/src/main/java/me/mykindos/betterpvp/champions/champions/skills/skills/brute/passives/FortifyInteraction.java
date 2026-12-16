package me.mykindos.betterpvp.champions.champions.skills.skills.brute.passives;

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
import org.jetbrains.annotations.NotNull;
import me.mykindos.betterpvp.champions.combat.damage.SkillDamageModifier;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;

import java.util.List;

/**
 * Fortify: the brute takes a share less damage, and deals the same share less. Both run at {@code HIGHEST}, where its
 * listener ran: the hit taken on the skill's own damage input, the hit dealt in the background.
 */
@Singleton
public class FortifyInteraction extends SkillInteraction<Fortify> {

    private static final int PARTICLES = 8;
    private static final double PARTICLE_RADIUS = 0.5;

    private final List<SkillInteraction<Fortify>> background;

    @Inject
    FortifyInteraction(Fortify skill, SkillLevelService levels, SkillCosts costs) {
        super(skill, EarlyDamageInputs.DAMAGE_TAKEN_HIGHEST, levels, costs);
        this.background = List.of(new Dealt());
    }

    @Override
    public @NotNull List<SkillInteraction<Fortify>> getBackground() {
        return background;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
        if (event != null) {
            doParticles(player);
            weaken(level, event);
        }
        return InteractionResult.Success.ADVANCE;
    }

    void weaken(int level, DamageEvent event) {
        event.addModifier(new SkillDamageModifier.Multiplier(skill, 1.0 - (skill.getPercent(level) / 100.0)));
    }

    private void doParticles(Player player) {
        final Location location = player.getLocation();
        for (int i = 0; i < PARTICLES; i++) {
            final double angle = Math.toRadians(((double) i / PARTICLES) * 360);
            Particle.DUST.builder()
                    .count(1)
                    .location(location.clone().add(Math.cos(angle) * PARTICLE_RADIUS, player.getHeight() / 2,
                            Math.sin(angle) * PARTICLE_RADIUS))
                    .color(Color.fromRGB(81, 184, 172), 0.5f)
                    .receivers(16)
                    .spawn();
        }
    }

    /** The fortified brute deals a hit. */
    private final class Dealt extends SkillInteraction<Fortify> {

        private Dealt() {
            super(FortifyInteraction.this.skill, EarlyDamageInputs.DAMAGE_DEALT_HIGHEST,
                    FortifyInteraction.this.levels, FortifyInteraction.this.costs);
        }

        @Override
        protected @NotNull InteractionResult start(@NotNull Player player, int level,
                                                   @NotNull InteractionContext context) {
            final DamageEvent event = context.getOrNull(InputMeta.DAMAGE_EVENT);
            if (event != null) {
                weaken(level, event);
            }
            return InteractionResult.Success.ADVANCE;
        }
    }
}
