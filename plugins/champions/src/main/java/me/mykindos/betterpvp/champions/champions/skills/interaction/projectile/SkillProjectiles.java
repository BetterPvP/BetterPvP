package me.mykindos.betterpvp.champions.champions.skills.interaction.projectile;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.champions.skills.Skill;
import me.mykindos.betterpvp.champions.champions.skills.level.SkillLevelService;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The projectiles skills on interactions have in flight, ticked here so no skill keeps its own map of them and its
 * own tick loop. Interactions are singletons that hold no per-player state, so the projectiles they fire live here.
 * <p>
 * Each tick, a projectile {@link SkillProjectile#finish() finishes} once it {@link SkillProjectile#isFinished() is
 * finished}, or once its caster is offline or no longer has the skill; otherwise it moves on. A caster's projectiles
 * are {@link SkillProjectile#discard() discarded} when they quit or die.
 */
@Singleton
public class SkillProjectiles implements Listener {

    private record Tracked(Skill skill, SkillProjectile projectile) {
    }

    private final Map<UUID, List<Tracked>> byCaster = new ConcurrentHashMap<>();
    private final SkillLevelService levels;

    @Inject
    SkillProjectiles(SkillLevelService levels) {
        this.levels = levels;
    }

    /**
     * Keep a projectile the caster fired with the skill moving until it is done.
     */
    public void track(@NotNull Player caster, @NotNull Skill skill, @NotNull SkillProjectile projectile) {
        byCaster.computeIfAbsent(caster.getUniqueId(), id -> new ArrayList<>()).add(new Tracked(skill, projectile));
    }

    /**
     * @return the projectiles the caster has in flight from the skill, oldest first
     */
    @SuppressWarnings("unchecked")
    public <P extends SkillProjectile> @NotNull List<P> of(@NotNull Player caster, @NotNull Skill skill) {
        final List<Tracked> tracked = byCaster.get(caster.getUniqueId());
        if (tracked == null) {
            return List.of();
        }
        return tracked.stream().filter(entry -> entry.skill() == skill).map(entry -> (P) entry.projectile()).toList();
    }

    /**
     * Remove every projectile the caster has in flight from the skill, showing nothing.
     */
    public void discard(@NotNull Player caster, @NotNull Skill skill) {
        final List<Tracked> tracked = byCaster.get(caster.getUniqueId());
        if (tracked == null) {
            return;
        }
        tracked.removeIf(entry -> {
            if (entry.skill() != skill) {
                return false;
            }
            entry.projectile().discard();
            return true;
        });
        byCaster.computeIfPresent(caster.getUniqueId(), (id, left) -> left.isEmpty() ? null : left);
    }

    private void discardAll(@NotNull UUID caster) {
        final List<Tracked> tracked = byCaster.remove(caster);
        if (tracked != null) {
            tracked.forEach(entry -> entry.projectile().discard());
        }
    }

    @UpdateEvent
    public void tick() {
        final Iterator<Map.Entry<UUID, List<Tracked>>> casters = byCaster.entrySet().iterator();
        while (casters.hasNext()) {
            final Map.Entry<UUID, List<Tracked>> entry = casters.next();
            final Player caster = Bukkit.getPlayer(entry.getKey());
            final Iterator<Tracked> iterator = entry.getValue().iterator();
            while (iterator.hasNext()) {
                final Tracked tracked = iterator.next();
                final SkillProjectile projectile = tracked.projectile();
                if (caster == null || !caster.isOnline() || levels.getEffectiveLevel(caster, tracked.skill()) <= 0
                        || projectile.isFinished()) {
                    projectile.finish();
                    iterator.remove();
                    continue;
                }
                projectile.tick();
            }
            if (entry.getValue().isEmpty()) {
                casters.remove();
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        discardAll(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        discardAll(event.getEntity().getUniqueId());
    }
}
