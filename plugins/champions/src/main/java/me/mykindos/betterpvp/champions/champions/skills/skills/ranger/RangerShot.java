package me.mykindos.betterpvp.champions.champions.skills.skills.ranger;

import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectiles;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A ranger's arrow or trident that a bow passive (Longshot, Farshot, Sharpshooter and the like) marked when it was
 * shot, kept by {@code SkillProjectiles} under the passive while it flies. It remembers where it was shot from and
 * draws the passive's trail. It is done once it lands, is gone, or its hit was {@link #take taken}; the projectile
 * itself is never removed with it.
 * <p>
 * The passives' listeners kept these in maps of their own, cleaned up by updaters and hit handlers.
 */
public final class RangerShot implements SkillProjectile {

    @Getter
    private final @NotNull Projectile projectile;
    @Getter
    private final @NotNull Location origin;
    private final @Nullable Consumer<@NotNull Location> trail;
    private final int trailEvery;
    /** What the passive remembers of the shot, such as Heavy Arrows' charge. */
    @Getter
    @Setter
    private double value;
    private int ticks;
    private boolean spent;

    /**
     * @param trail      drawn where the projectile is, every {@code trailEvery} ticks; null for none
     * @param trailEvery ticks between trails
     */
    public RangerShot(@NotNull Projectile projectile, @Nullable Consumer<@NotNull Location> trail, int trailEvery) {
        this.projectile = projectile;
        this.origin = projectile.getLocation();
        this.trail = trail;
        this.trailEvery = Math.max(1, trailEvery);
    }

    @Override
    public void tick() {
        if (trail != null && ticks++ % trailEvery == 0) {
            trail.accept(projectile.getLocation().add(new Vector(0, 0.25, 0)));
        }
    }

    @Override
    public boolean isFinished() {
        return spent || projectile.isDead() || !projectile.isValid()
                || (projectile instanceof AbstractArrow arrow && arrow.isInBlock());
    }

    @Override
    public void finish() {
    }

    @Override
    public void discard() {
    }

    /**
     * @return the caster's shot of the skill that is {@code projectile}, if it is still in flight, or null
     */
    public static @Nullable RangerShot find(@NotNull SkillProjectiles projectiles, @NotNull Player caster,
                                            @NotNull Skill skill, @Nullable Projectile projectile) {
        if (projectile == null) {
            return null;
        }
        for (SkillProjectile tracked : projectiles.<SkillProjectile>of(caster, skill)) {
            if (tracked instanceof RangerShot shot && shot.projectile == projectile && !shot.isFinished()) {
                return shot;
            }
        }
        return null;
    }

    /**
     * Like {@link #find}, and the shot is done: its hit counts once.
     */
    public static @Nullable RangerShot take(@NotNull SkillProjectiles projectiles, @NotNull Player caster,
                                            @NotNull Skill skill, @Nullable Projectile projectile) {
        final RangerShot shot = find(projectiles, caster, skill, projectile);
        if (shot != null) {
            shot.spent = true;
        }
        return shot;
    }
}
