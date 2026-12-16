package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.entity.Arrow;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * One arrow a prepared-arrow skill put in flight ({@link PreparedArrowSkillInteraction}), kept by
 * {@link SkillProjectiles} until it lands: it draws the skill's trail each tick, and carries what its shot's
 * {@link ProjectileModifiers} give it. The arrow itself is the game's own, so it flies and hits as any arrow does.
 * <p>
 * It carries the skill's effect to {@code 1 + pierces} targets, then it is spent: without augments, the first target
 * it hits, as {@code PrepareArrowSkill} did.
 */
public final class PreparedArrow implements SkillProjectile {

    private static final Vector TRAIL_OFFSET = new Vector(0, 0.25, 0);

    @Getter
    private final @NotNull Arrow arrow;
    @Getter
    private final @NotNull ProjectileModifiers modifiers;
    private final @NotNull Set<UUID> hits;
    private final @NotNull Consumer<@NotNull Location> trail;
    private int hitCount;

    /**
     * @param arrow     the arrow in flight
     * @param modifiers what the shot's arrows carry
     * @param trail     the skill's trail, drawn where the arrow is each tick
     */
    public PreparedArrow(@NotNull Arrow arrow, @NotNull ProjectileModifiers modifiers,
                         @NotNull Consumer<@NotNull Location> trail) {
        this.arrow = arrow;
        this.modifiers = modifiers;
        this.hits = modifiers.hitSet();
        this.trail = trail;
    }

    /**
     * Record a hit on {@code target}.
     *
     * @return which hit of this arrow it is, from 0, or -1 if the target was already hit by this shot (by this arrow
     * or, with Multishot, another of the shot's arrows), so it gets nothing more
     */
    public int hit(@NotNull UUID target) {
        if (isSpent() || !hits.add(target)) {
            return -1;
        }
        return hitCount++;
    }

    /**
     * @return the targets this arrow's shot has hit, which a Chain jump skips and adds to
     */
    public @NotNull Set<UUID> getHits() {
        return hits;
    }

    /**
     * @return whether the arrow has carried the skill to every target it may
     */
    public boolean isSpent() {
        return hitCount > modifiers.pierces();
    }

    @Override
    public void tick() {
        trail.accept(arrow.getLocation().add(TRAIL_OFFSET));
    }

    @Override
    public boolean isFinished() {
        return isSpent() || arrow.isDead() || !arrow.isValid() || arrow.isOnGround();
    }

    /**
     * The arrow lands as any arrow does; it just stops carrying the skill.
     */
    @Override
    public void finish() {
    }

    /**
     * The arrow stays where it is as a plain arrow.
     */
    @Override
    public void discard() {
    }
}
