package me.mykindos.betterpvp.core.combat.listeners.mythicmobs;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.entity.BaseEntity;
import com.ticxo.modelengine.api.entity.BukkitEntity;
import com.ticxo.modelengine.api.events.AddModelEvent;
import com.ticxo.modelengine.api.events.AnimationPlayEvent;
import com.ticxo.modelengine.api.events.ModelRegistrationEvent;
import com.ticxo.modelengine.api.events.RemoveModelEvent;
import com.ticxo.modelengine.api.generator.ModelGenerator;
import com.ticxo.modelengine.api.model.ActiveModel;
import com.ticxo.modelengine.api.model.ModeledEntity;
import com.ticxo.modelengine.api.model.bone.ModelBone;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.adapter.PluginAdapter;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.world.WorldUnloadEvent;

import java.util.Optional;

@PluginAdapter("ModelEngine")
@PluginAdapter("MythicMobs")
@BPvPListener
@Singleton
public class HealthBarAdapter implements Listener {

    private final Core core;
    private final TypedConfig<CombatConfig> combatConfig;
    private final Multimap<Entity, HealthBar> healthBars = ArrayListMultimap.create();

    @Inject
    HealthBarAdapter(Core core, TypedConfig<CombatConfig> combatConfig) {
        this.core = core;
        this.combatConfig = combatConfig;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMobSpawn(final AddModelEvent event) {
        if (!combatConfig.get().isHealthBarsEnabled()) {
            return;
        }

        final BaseEntity<?> base = event.getTarget().getBase();
        if (!(base instanceof BukkitEntity bukkitEntity)) {
            return;
        }

        spawnHealthBar(bukkitEntity.getOriginal(), event.getModel());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onDamage(final DamageEvent event) {
        if (!combatConfig.get().isHealthBarsEnabled()) {
            return;
        }

        this.healthBars.get(event.getDamagee()).removeIf(healthBar -> !healthBar.update());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRemove(final EntityRemoveEvent event) {
        this.healthBars.removeAll(event.getEntity()).forEach(HealthBar::despawn);
    }

    @EventHandler (priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void entityDeathEvent(EntityDeathEvent event) {
        this.healthBars.removeAll(event.getEntity()).forEach(HealthBar::despawn);
    }

    @EventHandler (priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(WorldUnloadEvent event) {
        healthBars.entries().removeIf(entry -> {
            if(entry.getKey().getWorld().equals(event.getWorld())) {
                entry.getValue().despawn();
                return true;
            }
            return false;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(final AnimationPlayEvent event) {
        if (!combatConfig.get().isHealthBarsEnabled() || !event.getProperty().getName().equals("death")) {
            return;
        }

        Bukkit.getScheduler().runTask(core, () -> this.healthBars.values().removeIf(healthBar -> {
            if (healthBar.getModel().equals(event.getModel())) {
                healthBar.despawn();
                return true;
            } else {
                return false;
            }
        }));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onModelRemove(final RemoveModelEvent event) {
        final BaseEntity<?> base = event.getModel().getModeledEntity().getBase();
        if (!(base instanceof BukkitEntity bukkitEntity)) {
            return;
        }

        this.healthBars.removeAll(bukkitEntity.getOriginal()).forEach(HealthBar::despawn);
    }

    @UpdateEvent
    public void ticker() {
        if (!combatConfig.get().isHealthBarsEnabled()) {
            return;
        }

        healthBars.values().removeIf(healthBar -> !healthBar.update());
    }

    @EventHandler
    public void onLoad(ModelRegistrationEvent event) {
        if (event.getPhase() != ModelGenerator.Phase.FINISHED) {
            return;
        }
        UtilServer.runTask(core, () -> {
            for (World world : Bukkit.getServer().getWorlds()) {
                for (LivingEntity entity : world.getLivingEntities()) {
                    final ModeledEntity modeledEntity = ModelEngineAPI.getModeledEntity(entity);
                    if (modeledEntity == null) {
                        continue;
                    }

                    for (ActiveModel model : modeledEntity.getModels().values()) {
                        spawnHealthBar(entity, model);
                    }
                }
            }
        });
    }

    private void spawnHealthBar(Entity entity, ActiveModel model) {
        if (entity.isDead() || !entity.isValid() ||  !(entity instanceof LivingEntity living)) {
            return; // Skip non-living
        }

        Bukkit.getScheduler().runTaskLater(core, () -> {
            final Optional<ModelBone> opt = model.getBone("bpvp_health");
            if (opt.isEmpty()) {
                return; // Skip non-existing health bar
            }

            final ModelBone bone = opt.get();
            final HealthBar healthBar = new HealthBar(model, bone);
            healthBar.update();
            healthBars.put(entity, healthBar);
        }, 1L);
    }

}
