package me.mykindos.betterpvp.core.mob.bars;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import dev.brauw.golem.api.ModelAddEvent;
import dev.brauw.golem.api.ShownBone;
import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.world.WorldUnloadEvent;

/** Gives a health bar to whoever wears a model with a bone for one. */
@Singleton
public class HealthBarListener implements Listener {

    private static final String BONE = "bpvp_health";

    private final Core core;
    private final TypedConfig<CombatConfig> combatConfig;
    private final Multimap<Entity, HealthBar> healthBars = ArrayListMultimap.create();

    @Inject
    HealthBarListener(Core core, TypedConfig<CombatConfig> combatConfig) {
        this.core = core;
        this.combatConfig = combatConfig;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void onModel(ModelAddEvent event) {
        if (combatConfig.get().isHealthBarsEnabled() && event.getWearer().getEntity() instanceof LivingEntity entity) {
            // The model has no place yet
            UtilServer.runTaskLater(core, () -> add(entity, event.getModel()), 1L);
        }
    }

    private void add(LivingEntity entity, ShownModel model) {
        if (entity.isValid()) {
            model.getBone(BONE).flatMap(ShownBone::getLocation).ifPresent(at -> healthBars.put(entity, new HealthBar(entity, model, at)));
        }
    }

    @UpdateEvent
    public void onUpdate() {
        healthBars.values().removeIf(healthBar -> !healthBar.update());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    void onRemove(EntityRemoveEvent event) {
        healthBars.removeAll(event.getEntity()).forEach(HealthBar::remove);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void onDeath(EntityDeathEvent event) {
        healthBars.removeAll(event.getEntity()).forEach(HealthBar::remove);
    }

    /** Entities of a world that unloads are never told to leave it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    void onWorldUnload(WorldUnloadEvent event) {
        healthBars.keySet().removeIf(entity -> entity.getWorld().equals(event.getWorld()));
    }
}
