package me.mykindos.betterpvp.progression.profession.fishing.bait.ability;

import me.mykindos.betterpvp.core.locale.Translations;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.EqualsAndHashCode;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.profession.fishing.model.Bait;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.FishHook;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Ability for the Event Bait item.
 * Similar to speedy bait but with special particle effects.
 */
@Singleton
@EqualsAndHashCode(callSuper = true)
public class EventBaitAbility extends BaitAbility {
    
    private final Progression plugin;

    /**
     * Creates a new event bait ability
     *
     * @param cooldownManager The cooldown manager
     * @param plugin The progression plugin
     */
    @Inject
    public EventBaitAbility(CooldownManager cooldownManager, Progression plugin) {
        super("event_bait", cooldownManager);
        this.plugin = plugin;
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("progression.ability.event-bait.name");
    }

    @Override
    public @NotNull Component getDisplayDescription() {
        return Translations.component("progression.ability.event-bait.description");
    }

    @Override
    protected Bait createBait() {
        return new Bait(getDuration()) {
            @Override
            public String getType() {
                return "Event";
            }

            @Override
            public Material getMaterial() {
                return Material.LIGHT_BLUE_GLAZED_TERRACOTTA;
            }

            @Override
            public double getRadius() {
                return radius;
            }

            @Override
            public double getMultiplier() {
                return multiplier;
            }

            @Override
            protected void onTrack(FishHook hook) {
                hook.setWaitTime((int) (hook.getWaitTime() / multiplier));
            }

            @Override
            public int getParticleInterval() {
                return 40;
            }

            @Override
            public void doParticles() {
                new BukkitRunnable() {
                    final double rIncrement = 1.0;
                    double r = rIncrement;
                    int count = 0;
                    final Location center = floatingEntity.getLocation();
                    final int colorIncrement = (int)((double) 255 / 15 * rIncrement);

                    final Collection<org.bukkit.entity.Player> receivers = center.getWorld().getNearbyPlayers(center, 48);

                    @Override
                    public void run() {
                        for (int degree = 0; degree < 360; degree += 10) {
                            double addX = r * Math.sin(Math.toRadians(degree));
                            double addY = 0.2;
                            double addZ = r * Math.cos(Math.toRadians(degree));
                            Location newLocation = new Location(center.getWorld(), center.getX() + addX, center.getY() + addY, center.getZ() + addZ);
                            if (r < 15) {
                                Particle.DUST.builder()
                                        .data(new Particle.DustOptions(org.bukkit.Color.fromRGB(0, Math.max(125, 0), Math.max(255 - colorIncrement * count, 0)), 1.5f))
                                        .location(newLocation)
                                        .receivers(receivers)
                                        .spawn();
                            } else {
                                this.cancel();
                            }
                        }
                        r += rIncrement;
                        count++;
                    }
                }.runTaskTimer(plugin, 0, 1);
            }
        };
    }
} 