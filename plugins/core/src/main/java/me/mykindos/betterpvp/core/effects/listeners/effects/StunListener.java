package me.mykindos.betterpvp.core.effects.listeners.effects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

@Singleton
public class StunListener implements Listener {

    private final EffectManager effectManager;

    @Inject
    StunListener(EffectManager effectManager) {
        this.effectManager = effectManager;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.hasChangedPosition()) {

            if (effectManager.hasEffect(event.getPlayer(), EffectTypes.STUN)) {
                event.setCancelled(true);
            }
        }
    }

}
