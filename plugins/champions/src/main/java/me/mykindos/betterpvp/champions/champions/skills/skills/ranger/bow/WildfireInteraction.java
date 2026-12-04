package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Wildfire (CLANS-220), the skill-specific override of Napalm Arrow: the field bursts as Napalm Arrow's does, then
 * keeps spreading while it burns. Each second its edge moves out by {@code growth-per-second} blocks, up to
 * {@code max-growth} blocks past the field's radius, and a ring of fresh flames catches there, burning until the field
 * would have gone out.
 * <p>
 * It is a whole Napalm Arrow behaviour of its own, so the shot, the lit arrow, the trail and the projectile augments
 * are Napalm Arrow's, and its flames are Napalm Arrow's: the same damage, burn and stat lookup.
 * <p>
 * Only the player with the crystal in their held bow gets this; everyone else's Napalm Arrow is Napalm Arrow.
 */
@Getter
public class WildfireInteraction extends NapalmArrowInteraction {

    /** The flames in each ring of growth. */
    static final int RING_FLAMES = 12;

    private final double growthPerSecond;
    private final double maxGrowth;

    public WildfireInteraction(@NotNull NapalmArrowInteraction napalmArrow, @NotNull SkillLevelService levels,
                               @NotNull SkillCosts costs, @NotNull PreparedArrows arrows,
                               @NotNull Champions champions, @NotNull ChampionsManager manager,
                               @NotNull DamageEventProcessor damage, double growthPerSecond, double maxGrowth) {
        super(napalmArrow.getSkill(), levels, costs, arrows, champions, manager, damage);
        this.growthPerSecond = growthPerSecond;
        this.maxGrowth = maxGrowth;
    }

    @Override
    protected void burst(@NotNull Player caster, @NotNull Location location, int level) {
        super.burst(caster, location, level);
        final double radius = skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level));
        final long duration = (long) (skill.stat(caster, SkillStat.DURATION, skill.getDuration(level)) * 20);
        final List<Double> rings = rings(radius, growthPerSecond, maxGrowth, duration / 20.0);
        if (rings.isEmpty()) {
            return;
        }
        final List<Item> flames = new ArrayList<>();
        new BukkitRunnable() {
            private int ring;

            @Override
            public void run() {
                if (ring >= rings.size() || !caster.isOnline()) {
                    this.cancel();
                    return;
                }
                // Each ring burns for what is left of the field
                final long left = Math.max(50L, duration * 50L - (ring + 1) * 1000L);
                for (Location spot : ring(location, rings.get(ring++))) {
                    final Item flame = flame(caster, spot, left);
                    flame.setVelocity(new Vector(0, 0.15, 0));
                    flames.add(flame);
                }
                if (ring == 1) {
                    glow(location.getWorld(), flames);
                }
            }
        }.runTaskTimer(champions, 20L, 20L);
    }

    /**
     * @param radius   the field's radius, where it starts growing from
     * @param growth   blocks it grows each second
     * @param max      blocks it may grow in all
     * @param lifetime seconds the field burns
     * @return the radius of each ring of growth, one a second while the field still burns and it can still grow
     */
    static @NotNull List<Double> rings(double radius, double growth, double max, double lifetime) {
        final List<Double> rings = new ArrayList<>();
        if (growth <= 0 || max <= 0) {
            return rings;
        }
        double grown = 0;
        for (int second = 1; second < lifetime && grown < max; second++) {
            grown = Math.min(max, grown + growth);
            rings.add(radius + grown);
        }
        return rings;
    }

    /**
     * @return {@link #RING_FLAMES} spots evenly around {@code center}, {@code distance} blocks out on the level
     */
    static @NotNull List<Location> ring(@NotNull Location center, double distance) {
        final List<Location> spots = new ArrayList<>(RING_FLAMES);
        for (int i = 0; i < RING_FLAMES; i++) {
            final double angle = 2 * Math.PI * i / RING_FLAMES;
            spots.add(center.clone().add(Math.cos(angle) * distance, 0.2, Math.sin(angle) * distance));
        }
        return spots;
    }
}
