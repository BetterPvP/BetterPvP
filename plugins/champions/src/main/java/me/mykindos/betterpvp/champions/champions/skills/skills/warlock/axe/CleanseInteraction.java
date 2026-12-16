package me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.HealthSacrifice;
import me.mykindos.betterpvp.champions.champions.skills.skills.warlock.axe.bloodeffects.BloodCircleEffect;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectClearEvent;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.math.VectorLine;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Cleanse, on right click with an axe: clears negative effects from the warlock and the allies around them and makes
 * them immune for a moment, paid in health. The listener skill's {@code canUse}, which refused a use that would leave
 * the warlock at 1 health or less, is {@link #beforeCosts}.
 */
@Singleton
public class CleanseInteraction extends SkillInteraction<Cleanse> {

    private final Champions champions;
    private final EffectManager effects;

    @Inject
    CleanseInteraction(Cleanse skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                       EffectManager effects) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.effects = effects;
    }

    @Override
    protected @Nullable InteractionResult beforeCosts(@NotNull Player player, int level,
                                                      @NotNull InteractionContext context) {
        return HealthSacrifice.refuse(player, skill, level, skill.getHealthReduction(level));
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        double healthReduction = skill.getHealthReduction(level);
        final double range = skill.stat(player, SkillStat.RADIUS, skill.getRange(level));
        final long duration = (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1.0f, 0.9f);
        effects.addEffect(player, EffectTypes.IMMUNE, duration);

        for (Player ally : UtilPlayer.getNearbyAllies(player, player.getLocation(), range)) {

            if (player.getHealth() - (healthReduction + skill.getHealthReductionPerPlayerAffected(level)) < 1) {
                break;
            }
            healthReduction += skill.getHealthReductionPerPlayerAffected(level);

            effects.addEffect(ally, EffectTypes.IMMUNE, duration);
            UtilMessage.message(ally, "core.prefix.cleanse", "champions.skill.warlock.cleanse.cleansed", Component.text(player.getName(), NamedTextColor.GREEN));
            UtilServer.callEvent(new EffectClearEvent(ally));
        }

        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);
        UtilServer.callEvent(new EffectClearEvent(player));

        BloodCircleEffect.runEffect(champions, player.getLocation().add(new Vector(0, 0.1, 0)), range, Color.fromRGB(255, 255, 150), Color.fromRGB(150, 255, 200));
        final Collection<Player> receivers = player.getWorld().getNearbyPlayers(player.getLocation(), 48);
        // Create icon
        double div = 0.5;
        double in = 0.25;
        for (int i = 0; i < 4; i++) {
            Location l1 = player.getLocation().add(new Vector(range * div, 0.1, 0).rotateAroundY(Math.toRadians(i * 90)));
            Location l2 = player.getLocation().add(new Vector(range * div * in, 0.1, range * div * in).rotateAroundY(Math.toRadians(i * 90d)));
            Location l3 = player.getLocation().add(new Vector(0, 0.1, range * div).rotateAroundY(Math.toRadians(i * 90)));

            for (Location l : VectorLine.withStepSize(l1, l2, 0.15d).toLocations()) {
                Particle.END_ROD.builder()
                        .location(l)
                        .receivers(receivers)
                        .speed(0.f)
                        .spawn();
            }
            for (Location l : VectorLine.withStepSize(l2, l3, 0.15d).toLocations()) {
                Particle.END_ROD.builder()
                        .location(l)
                        .receivers(receivers)
                        .speed(0.f)
                        .spawn();
            }
        }
        return InteractionResult.Success.ADVANCE;
    }
}
