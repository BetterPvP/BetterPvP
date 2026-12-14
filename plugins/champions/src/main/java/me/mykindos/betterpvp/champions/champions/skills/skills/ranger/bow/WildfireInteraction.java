package me.mykindos.betterpvp.champions.champions.skills.skills.ranger.bow;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedFactory;
import dagger.assisted.AssistedInject;
import lombok.Getter;
import me.mykindos.betterpvp.champions.Champions;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.PreparedArrows;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.champions.champions.skills.listeners.SkillCosts;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Wildfire (CLANS-220), the skill-specific override of Napalm Arrow: the field bursts as Napalm Arrow's does, then
 * keeps spreading while it burns. Once the burst has come down, the field's edge moves out by
 * {@code growth-per-second} blocks every second, up to {@code max-growth} blocks past the field's radius. Each time, a
 * ring of fresh flames catches there on the ground, with a circle of fire and a whoosh so the spread reads at a
 * glance. Each ring burns until the field would have gone out.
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

    /** Fire particles drawn around each ring as it catches, per block of its radius. */
    static final int RING_PARTICLES_PER_BLOCK = 8;

    /** Ticks to wait at most for the burst to come down before the field starts growing anyway. */
    static final int MAX_SETTLE_TICKS = 40;

    /** How many blocks up and down a ring flame looks for the ground under its spot. */
    static final int GROUND_SEARCH = 4;

    private final double growthPerSecond;
    private final double maxGrowth;

    @AssistedInject
    public WildfireInteraction(@Assisted @NotNull NapalmArrowInteraction napalmArrow, @NotNull SkillLevelService levels,
                               @NotNull SkillCosts costs, @NotNull PreparedArrows arrows, @NotNull Champions champions,
                               @NotNull ChampionsManager manager, @NotNull DamageEventProcessor damage,
                               @Assisted("growthPerSecond") double growthPerSecond,
                               @Assisted("maxGrowth") double maxGrowth) {
        super(napalmArrow.getSkill(), levels, costs, arrows, champions, manager, damage);
        this.growthPerSecond = growthPerSecond;
        this.maxGrowth = maxGrowth;
    }

    /** Builds it from what it rewrites and the augment tier's values. */
    @AssistedFactory
    public interface Factory {
        @NotNull WildfireInteraction create(@NotNull NapalmArrowInteraction napalmArrow,
                                            @Assisted("growthPerSecond") double growthPerSecond,
                                            @Assisted("maxGrowth") double maxGrowth);
    }

    @Override
    protected @NotNull List<Item> burst(@NotNull Player caster, @NotNull Location location, int level) {
        final List<Item> thrown = super.burst(caster, location, level);
        if (growthPerSecond <= 0 || maxGrowth <= 0) {
            return thrown;
        }
        final double radius = skill.stat(caster, SkillStat.RADIUS, skill.getRadius(level));
        final long duration = (long) (skill.stat(caster, SkillStat.DURATION, skill.getDuration(level)) * 20);
        final World world = location.getWorld();
        final Location center = ground(location);
        new BukkitRunnable() {
            private final List<Item> flames = new ArrayList<>();
            private long tick;
            private long settledAt;
            private List<Double> rings;
            private int ring;

            @Override
            public void run() {
                tick++;
                if (!caster.isOnline() || tick >= duration) {
                    this.cancel();
                    return;
                }
                if (rings == null) {
                    // Wait for the burst to come down, so the first ring isn't lost among flames still in the air
                    if (tick < MAX_SETTLE_TICKS && !settled(thrown)) {
                        return;
                    }
                    settledAt = tick;
                    rings = rings(radius, growthPerSecond, maxGrowth, (duration - tick) / 20.0 + 1);
                }
                if ((tick - settledAt) % 20 != 0) {
                    return;
                }
                if (ring >= rings.size()) {
                    this.cancel();
                    return;
                }
                final double distance = rings.get(ring++);
                // Each ring burns for what is left of the field
                final long left = Math.max(50L, (duration - tick) * 50L);
                for (Location spot : ring(center, distance)) {
                    final Item flame = flame(caster, ground(spot), left);
                    flame.setVelocity(new Vector(0, 0.1, 0));
                    flames.add(flame);
                }
                ignite(world, center, distance);
                if (ring == 1) {
                    glow(world, flames);
                }
            }
        }.runTaskTimer(champions, 1L, 1L);
        return thrown;
    }

    /**
     * @return whether most of the burst's flames have come down: landed, or gone
     */
    static boolean settled(@NotNull List<Item> thrown) {
        if (thrown.isEmpty()) {
            return true;
        }
        int down = 0;
        for (Item flame : thrown) {
            if (flame.isDead() || !flame.isValid() || flame.isOnGround()) {
                down++;
            }
        }
        return down * 2 >= thrown.size();
    }

    /**
     * The ring catching: a circle of fire along it and a whoosh, so each step of the spread is seen and heard.
     */
    private void ignite(@NotNull World world, @NotNull Location center, double distance) {
        final int points = Math.max(RING_FLAMES, (int) Math.ceil(distance * RING_PARTICLES_PER_BLOCK));
        for (int i = 0; i < points; i++) {
            final double angle = 2 * Math.PI * i / points;
            final Location spot = ground(center.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
            world.spawnParticle(Particle.FLAME, spot, 2, 0.1, 0.05, 0.1, 0.01);
        }
        world.playSound(center, Sound.ITEM_FIRECHARGE_USE, 0.8F, 0.8F);
    }

    /**
     * @return {@code spot} moved onto the top of the ground near it, or {@code spot} itself if there is none close by
     */
    static @NotNull Location ground(@NotNull Location spot) {
        final World world = spot.getWorld();
        final int x = spot.getBlockX();
        final int y = spot.getBlockY();
        final int z = spot.getBlockZ();
        for (int dy = GROUND_SEARCH; dy >= -GROUND_SEARCH; dy--) {
            final Block block = world.getBlockAt(x, y + dy, z);
            if (block.isSolid() && block.getRelative(0, 1, 0).isPassable()) {
                return new Location(world, spot.getX(), block.getY() + 1.2, spot.getZ());
            }
        }
        return spot;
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
