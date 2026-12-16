package me.mykindos.betterpvp.champions.champions.skills.skills.mage.data;

import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.ProjectileModifiers;
import me.mykindos.betterpvp.champions.champions.skills.interaction.projectile.SkillProjectile;
import org.bukkit.Particle;
import org.bukkit.entity.LargeFireball;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;

/**
 * One Fire Blast fireball in flight, with what its explosion carries: the use's modifiers and the targets it (or the
 * other fireballs of its use) already hit. {@code SkillProjectiles} ticks it, trailing lava, instead of the skill's
 * own set and updater.
 */
@Getter
public final class FireBlastProjectile implements SkillProjectile {

    private final LargeFireball fireball;
    private final ProjectileModifiers modifiers;
    private final Set<UUID> hits;

    public FireBlastProjectile(@NotNull LargeFireball fireball, @NotNull ProjectileModifiers modifiers) {
        this.fireball = fireball;
        this.modifiers = modifiers;
        this.hits = modifiers.hitSet();
    }

    @Override
    public void tick() {
        Particle.LAVA.builder().location(fireball.getLocation()).receivers(30).count(1).spawn();
    }

    @Override
    public boolean isFinished() {
        return fireball.isDead() || !fireball.isValid();
    }

    @Override
    public void finish() {
        discard();
    }

    @Override
    public void discard() {
        if (fireball.isValid()) {
            fireball.remove();
        }
    }
}
