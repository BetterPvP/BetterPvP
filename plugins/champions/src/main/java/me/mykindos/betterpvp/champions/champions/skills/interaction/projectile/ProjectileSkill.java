package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A skill that fires projectiles, one per call. {@link ProjectileVolley} calls it once for each direction of a use,
 * so anything that changes how many projectiles fire, or where they go, does it in one place for every projectile
 * skill.
 *
 * @param <P> what one launch produces: the skill's projectile, entity or thrown item
 */
@FunctionalInterface
public interface ProjectileSkill<P> {

    /**
     * Fire one projectile.
     *
     * @param player    the caster
     * @param level     the level the skill runs at
     * @param direction where this projectile goes, a unit vector
     * @param modifiers what this use's projectiles carry: damage multiplier, pierces, chains
     * @return what was fired, or null if nothing was (it is left out of the volley)
     */
    @Nullable P launch(@NotNull Player player, int level, @NotNull Vector direction,
                       @NotNull ProjectileModifiers modifiers);
}
