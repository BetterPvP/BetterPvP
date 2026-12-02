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

@Singleton
public class VanishListener implements Listener {
    private final EffectManager effectManager;
    private final Core core;

    @Inject
    VanishListener(EffectManager effectManager, Core core) {
        this.effectManager = effectManager;
        this.core = core;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event) {
        effectManager.getAllEntitiesWithEffects().stream()
                .filter(livingEntity -> effectManager.hasEffect(livingEntity, EffectTypes.VANISH))
                .forEach(livingEntity -> event.getPlayer().hideEntity(core, livingEntity));

    }
}
