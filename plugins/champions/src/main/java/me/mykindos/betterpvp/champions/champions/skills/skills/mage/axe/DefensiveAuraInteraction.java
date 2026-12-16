package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.skills.interaction.SkillInteraction;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.StatContainer;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.interaction.input.InteractionInputs;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Defensive Aura, on right click with an axe: the mage and every ally within the radius get a health boost for the
 * duration and are healed by it, and a ring spreads out to the radius. The listener skill's {@code activate},
 * unchanged; the radius and duration go through the stat lookup.
 */
@Singleton
public class DefensiveAuraInteraction extends SkillInteraction<DefensiveAura> {

    private final Champions champions;
    private final EffectManager effects;
    private final ClientManager clients;

    @Inject
    DefensiveAuraInteraction(DefensiveAura skill, SkillLevelService levels, SkillCosts costs, Champions champions,
                             EffectManager effects, ClientManager clients) {
        super(skill, InteractionInputs.RIGHT_CLICK, levels, costs);
        this.champions = champions;
        this.effects = effects;
        this.clients = clients;
    }

    @Override
    protected @NotNull InteractionResult start(@NotNull Player player, int level, @NotNull InteractionContext context) {
        final int strength = skill.getHealthBoostStrength();
        final long duration = (long) (skill.stat(player, SkillStat.DURATION, skill.getDuration(level)) * 1000L);
        final double radius = skill.stat(player, SkillStat.RADIUS, skill.getRadius(level));
        effects.addEffect(player, player, EffectTypes.HEALTH_BOOST, skill.getName(), strength, duration);
        player.playSound(player, Sound.ENTITY_ZOMBIE_VILLAGER_CONVERTED, 1f, 0.8f);

        if (player.getAttribute(Attribute.MAX_HEALTH) != null) {
            final double userHeal = UtilEntity.health(player, 4d * strength);
            final StatContainer playerStats = clients.search().online(player).getStatContainer();
            playerStats.incrementStat(ClientStat.HEAL_SELF_DEFENSIVE_AURA, userHeal);

            for (Player target : UtilPlayer.getNearbyAllies(player, player.getLocation(), radius)) {
                effects.addEffect(target, player, EffectTypes.HEALTH_BOOST, skill.getName(), strength, duration);
                if (target.getAttribute(Attribute.MAX_HEALTH) == null) {
                    continue;
                }
                final double targetHeal = UtilEntity.health(target, 4d * strength);
                UtilMessage.message(target, skill.getClassType().getDisplayName(),
                        "champions.skill.mage.defensive-aura.casted-on",
                        Component.text(player.getName(), NamedTextColor.YELLOW),
                        skill.getDisplayName().color(NamedTextColor.GREEN));
                target.playSound(target, Sound.ENTITY_VILLAGER_WORK_CLERIC, 1f, 1.1f);
                target.spawnParticle(Particle.HEART, target.getLocation().add(new Vector(0, 1, 0)), 6, 0.5, 0.5, 0.5);
                playerStats.incrementStat(ClientStat.HEAL_DEALT_DEFENSIVE_AURA, targetHeal);
                clients.search().online(target).getStatContainer()
                        .incrementStat(ClientStat.HEAL_RECEIVED_DEFENSIVE_AURA, targetHeal);
            }
        }

        ring(player.getLocation(), radius);
        return InteractionResult.Success.ADVANCE;
    }

    /** The ring that spreads out to the radius, one block a tick, fading from white to red, ending in hearts. */
    private void ring(Location center, double radius) {
        new BukkitRunnable() {
            final double rIncrement = 1.0;
            double r = rIncrement;
            int count = 0;
            final int colorIncrement = (int) (255 / radius * rIncrement);
            final Collection<Player> receivers = center.getWorld().getNearbyPlayers(center, 48);

            @Override
            public void run() {
                for (int degree = 0; degree < 360; degree += 10) {
                    final double addX = r * Math.sin(Math.toRadians(degree));
                    final double addZ = r * Math.cos(Math.toRadians(degree));
                    final Location point = new Location(center.getWorld(), center.getX() + addX, center.getY() + 0.2,
                            center.getZ() + addZ);
                    if (r < radius) {
                        final int fade = Math.max(255 - colorIncrement * count, 0);
                        Particle.DUST.builder()
                                .data(new Particle.DustOptions(org.bukkit.Color.fromRGB(255, fade, fade), 1.5f))
                                .location(point)
                                .receivers(receivers)
                                .spawn();
                    } else {
                        Particle.HEART.builder().location(point).receivers(receivers).spawn();
                        this.cancel();
                    }
                }
                r += rIncrement;
                count++;
            }
        }.runTaskTimer(champions, 0, 1);
    }
}
