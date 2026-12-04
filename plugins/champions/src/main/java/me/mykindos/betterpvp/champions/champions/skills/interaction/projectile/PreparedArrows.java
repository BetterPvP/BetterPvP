package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Getter;
import me.mykindos.betterpvp.champions.champions.builds.menus.events.SkillDequipEvent;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.combat.BowChargeTracker;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * The prepared arrows of prepared-arrow skills on interactions ({@link PreparedArrowSkillInteraction}): which players
 * have readied which skill for their next shot, and the arrows those shots put in flight. Interactions are singletons
 * that hold no per-player state, so it lives here.
 * <p>
 * A preparation remembers how the use's {@link ProjectileModifiers} are changed (by the projectile augments, or not at
 * all), because the use is paid for when it is prepared but fired by the next shot. It is kept through death, as
 * {@code PrepareSkill} kept it, and dropped when the player quits or takes the skill out of their build.
 */
@Singleton
public class PreparedArrows implements Listener {

    private final Map<UUID, Map<Skill, UnaryOperator<ProjectileModifiers>>> prepared = new ConcurrentHashMap<>();

    /** Keeps the arrows in flight moving, with their trail, until they land. */
    @Getter
    private final SkillProjectiles projectiles;

    /** Deals the damage of a Chain jump. */
    @Getter
    private final DamageEventProcessor damage;

    /** Gives the extra arrows of a shot its draw strength, which arrow damage scales by. */
    @Getter
    private final BowChargeTracker charges;

    @Inject
    public PreparedArrows(SkillProjectiles projectiles, DamageEventProcessor damage, BowChargeTracker charges) {
        this.projectiles = projectiles;
        this.damage = damage;
        this.charges = charges;
    }

    /**
     * Ready the skill for the player's next shot.
     *
     * @param change what to do to the shot's modifiers when it is fired
     */
    public void prepare(@NotNull Player player, @NotNull Skill skill,
                        @NotNull UnaryOperator<ProjectileModifiers> change) {
        prepared.computeIfAbsent(player.getUniqueId(), id -> new ConcurrentHashMap<>()).put(skill, change);
    }

    /**
     * @return whether the player has readied the skill and not yet shot it
     */
    public boolean isPrepared(@NotNull Player player, @NotNull Skill skill) {
        final Map<Skill, UnaryOperator<ProjectileModifiers>> skills = prepared.get(player.getUniqueId());
        return skills != null && skills.containsKey(skill);
    }

    /**
     * @return whether the player has readied any prepared-arrow skill on interactions
     */
    public boolean isPrepared(@NotNull Player player) {
        final Map<Skill, UnaryOperator<ProjectileModifiers>> skills = prepared.get(player.getUniqueId());
        return skills != null && !skills.isEmpty();
    }

    /**
     * @return the change the player readied the skill with, without spending it, or null if it isn't readied
     */
    public @Nullable UnaryOperator<ProjectileModifiers> peek(@NotNull Player player, @NotNull Skill skill) {
        final Map<Skill, UnaryOperator<ProjectileModifiers>> skills = prepared.get(player.getUniqueId());
        return skills == null ? null : skills.get(skill);
    }

    /**
     * Spend the player's preparation of the skill.
     *
     * @return the change it was readied with, if it was
     */
    public @NotNull Optional<UnaryOperator<ProjectileModifiers>> take(@NotNull Player player, @NotNull Skill skill) {
        final Map<Skill, UnaryOperator<ProjectileModifiers>> skills = prepared.get(player.getUniqueId());
        if (skills == null) {
            return Optional.empty();
        }
        final UnaryOperator<ProjectileModifiers> change = skills.remove(skill);
        prepared.computeIfPresent(player.getUniqueId(), (id, left) -> left.isEmpty() ? null : left);
        return Optional.ofNullable(change);
    }

    /**
     * @return the prepared arrow of the skill the player has in flight as {@code arrow}, or null if it is none. A
     * skill may track more than its arrows (Tether Shot's tether), so anything else is skipped.
     */
    public @Nullable PreparedArrow find(@NotNull Player player, @NotNull Skill skill, @NotNull Arrow arrow) {
        for (SkillProjectile tracked : projectiles.<SkillProjectile>of(player, skill)) {
            if (tracked instanceof PreparedArrow prepared && prepared.getArrow() == arrow) {
                return prepared;
            }
        }
        return null;
    }

    @EventHandler
    public void onDequip(SkillDequipEvent event) {
        take(event.getPlayer(), event.getBuildSkill().getSkill());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        prepared.remove(event.getPlayer().getUniqueId());
    }
}
