package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

/**
 * A projectile a skill fired that {@link SkillProjectiles} keeps moving until it is done. Core's
 * {@code Projectile} already has {@link #tick()}, so a subclass of it only adds the rest.
 */
public interface SkillProjectile {

    /**
     * Move the projectile on by one tick.
     */
    void tick();

    /**
     * @return whether the projectile has run its course and should {@link #finish()}
     */
    boolean isFinished();

    /**
     * End the projectile where it is, with whatever it shows when it ends (it ran its course, or its caster no
     * longer has the skill).
     */
    void finish();

    /**
     * Remove the projectile at once, showing nothing (its caster quit, died or unequipped the skill).
     */
    void discard();
}
