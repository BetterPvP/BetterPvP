package me.mykindos.betterpvp.core.effects.listeners.effects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

@Singleton
public class VanishListener implements Listener {
    private final EffectManager effectManager;

    @Inject
    VanishListener(EffectManager effectManager) {
        this.effectManager = effectManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event) {
        effectManager.getAllEntitiesWithEffects().stream()
                .filter(livingEntity -> effectManager.hasEffect(livingEntity, EffectTypes.VANISH))
                .forEach(livingEntity -> event.getPlayer().hideEntity(JavaPlugin.getPlugin(Core.class), livingEntity));

    }
}
