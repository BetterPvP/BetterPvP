package me.mykindos.betterpvp.core.scene.mob.listener;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.mob.SceneMob;
import me.mykindos.betterpvp.core.scene.mob.sound.MobSound;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRemoveEvent;

/**
 * Tears a {@link SceneMob} out of the scene registry when its backing entity is removed by anything
 * other than the framework (death, another plugin, ...). Without this, a killed mob would linger
 * forever in the registry - still ticked, still holding references to its target and threat table.
 * A chunk-managed mob is torn out only when its body dies. For any other cause the materialization
 * controller spawns its body again.
 */
@Singleton
public class MobLifecycleListener implements Listener {

    private final SceneObjectRegistry registry;

    @Inject
    MobLifecycleListener(SceneObjectRegistry registry) {
        this.registry = registry;
    }

    /**
     * Plays the mob's {@link MobSound#DEATH} cue on an actual death. Kept separate from
     * {@link #onRemove} because that fires for every removal cause (despawn, chunk unload) - a death
     * sound should only accompany a real death, which fires here first.
     */
    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        final SceneMob mob = registry.getObject(event.getEntity(), SceneMob.class);
        if (mob != null) {
            mob.getSounds().play(MobSound.DEATH);
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler
    public void onRemove(EntityRemoveEvent event) {
        final SceneMob mob = registry.getObject(event.getEntity(), SceneMob.class);
        // isDespawning skips the removal our own remove() causes.
        if (mob != null && mob.isRegistered() && !mob.isDespawning()
                && (!mob.isChunkManaged() || event.getCause() == EntityRemoveEvent.Cause.DEATH)) {
            mob.remove();
        }
    }

}
