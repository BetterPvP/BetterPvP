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
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;

/**
 * Bloodshed, on right click with an axe: the warlock gives speed to themself and their allies around them, paying
 * health for it, more for each ally reached. The listener skill's {@code canUse}, which refused a use that would leave
 * the warlock at 1 health or less, is {@link #beforeCosts}.
 */
@Singleton
public class BloodshedInteraction extends SkillInteraction<Bloodshed> {

    private final Champions champions;
    private final EffectManager effects;

    @Inject
    BloodshedInteraction(Bloodshed skill, SkillLevelService levels, SkillCosts costs, Champions champions,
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
        bloodshed(player, level);
        return InteractionResult.Success.ADVANCE;
    }

    /**
     * One use: speed for the warlock and the allies it reaches, the health paid, and the effects.
     *
     * @return the health the warlock sacrificed
     */
    double bloodshed(@NotNull Player player, int level) {
        double healthReduction = skill.getHealthReduction(level);
        final long speedMillis = (long) (skill.stat(player, SkillStat.DURATION, skill.getBaseDuration()) * 1000);

        effects.addEffect(player, EffectTypes.SPEED, skill.getSpeedStrength(), speedMillis);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 2.0f, 0.3f);
        player.playSound(player.getLocation(), Sound.BLOCK_CONDUIT_AMBIENT, 2.0f, 2.0f);

        for (Player target : UtilPlayer.getNearbyAllies(player, player.getLocation(),
                skill.stat(player, SkillStat.RADIUS, skill.getBaseRadius() + level))) {

            if (player.getHealth() - (healthReduction + skill.getHealthReductionPerPlayerAffected(level)) < 1) {
                break;
            }

            effects.addEffect(target, EffectTypes.SPEED, skill.getSpeedStrength(), speedMillis);
            UtilMessage.message(target, skill.getName(), "champions.skill.warlock.bloodshed.gave-speed",
                    Component.text(player.getName(), NamedTextColor.YELLOW),
                    Translations.component("champions.skill.effect.speed",
                            Component.text(UtilFormat.getRomanNumeral(skill.getSpeedStrength()))).color(NamedTextColor.WHITE),
                    Component.text(String.valueOf(skill.stat(player, SkillStat.DURATION, skill.getDuration(level))), NamedTextColor.GREEN));
            player.playSound(player.getLocation(), Sound.BLOCK_CONDUIT_AMBIENT, 2.0f, 2.0f);
            healthReduction += skill.getHealthReductionPerPlayerAffected(level);
        }
        UtilPlayer.slowHealth(champions, player, -healthReduction, 5, false);

        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        BloodCircleEffect.runEffect(champions, player.getLocation().add(new Vector(0, 0.1, 0)), radius, Color.fromRGB(255, 150, 255), Color.fromRGB(255, 100, 100));
        final Collection<Player> receivers = player.getWorld().getNearbyPlayers(player.getLocation(), 48);
        new BukkitRunnable() {
            int t = 0;
            final double mult = 0.5;
            final Location center = player.getLocation().add(new Vector(0, 0.25, 0));

            @Override
            public void run() {
                for (int i = 0; i < 8; i++) {
                    Location l = center.clone().add(new Vector(radius * mult, 0.5d * t, 0).rotateAroundY(Math.toRadians(45d * i + 36d * t)));
                    Particle.SNOWFLAKE.builder()
                            .location(l)
                            .receivers(receivers)
                            .speed(0.0f)
                            .spawn();
                }
                t++;
                if (t > 10)
                    this.cancel();
            }
        }.runTaskTimer(champions, 0, 1);
        return healthReduction;
    }
}
