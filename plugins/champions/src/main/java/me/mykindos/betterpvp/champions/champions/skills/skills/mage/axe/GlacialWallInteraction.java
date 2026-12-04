package me.mykindos.betterpvp.champions.champions.skills.skills.mage.axe;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.stat.SkillStat;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Glacial Wall (CLANS-220), the skill-specific override of Ice Prison: where the orb lands it builds a wall of ice
 * {@code height} blocks high and {@code width} wide, facing the mage, instead of a sphere. The wall lasts as long as
 * the prison would.
 * <p>
 * Everything else is Ice Prison's: the throw, the cooldown, breaking it early by sneaking and using it again (the wall
 * is part of the mage's prison) and shattering it on death.
 * <p>
 * Only the player with the crystal in their held axe gets this; everyone else's Ice Prison is Ice Prison.
 */
public class GlacialWallInteraction extends IcePrisonInteraction {

    @Getter
    private final int width;
    @Getter
    private final int height;

    public GlacialWallInteraction(@NotNull IcePrisonInteraction icePrison, int width, int height) {
        super(icePrison);
        this.width = width;
        this.height = height;
    }

    @Override
    protected void freeze(@NotNull Player thrower, int level, @NotNull Location center) {
        center.getWorld().playSound(center, Sound.BLOCK_GLASS_STEP, 1f, 1f);
        center.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);

        final double duration = skill.stat(thrower, SkillStat.DURATION, skill.getDuration(level));
        for (Location loc : wall(thrower.getLocation(), center, width, height)) {
            placeIce(thrower, loc, duration);
        }
    }

    /**
     * The blocks of a wall standing on {@code center}'s block, {@code width} wide across the line from {@code from}
     * to it (so it faces whoever stands at {@code from}) and {@code height} high.
     *
     * @return the block locations, bottom row first
     */
    static @NotNull List<Location> wall(@NotNull Location from, @NotNull Location center, int width, int height) {
        final Vector facing = center.toVector().subtract(from.toVector()).setY(0);
        if (facing.lengthSquared() < 1.0E-6) {
            facing.setX(0).setZ(1);
        }
        // Snap to the nearer axis, so the wall is a straight line of whole blocks
        final Vector across = Math.abs(facing.getX()) >= Math.abs(facing.getZ())
                ? new Vector(0, 0, 1)
                : new Vector(1, 0, 0);
        final Location base = center.getBlock().getLocation();
        final int half = width / 2;
        final List<Location> blocks = new ArrayList<>(width * height);
        for (int y = 0; y < height; y++) {
            for (int i = -half; i < width - half; i++) {
                blocks.add(base.clone().add(across.clone().multiply(i)).add(0, y, 0));
            }
        }
        return blocks;
    }
}
