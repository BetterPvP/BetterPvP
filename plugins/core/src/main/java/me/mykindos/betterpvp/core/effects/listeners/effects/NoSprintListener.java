package me.mykindos.betterpvp.core.effects.listeners.effects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerToggleSprintEvent;

@Singleton
public class NoSprintListener implements Listener {

    private final EffectManager effectManager;

    @Inject
    NoSprintListener(EffectManager effectManager) {
        this.effectManager = effectManager;
    }

    @EventHandler
    public void onSprint(PlayerToggleSprintEvent event) {
        if (effectManager.hasEffect(event.getPlayer(), EffectTypes.NO_SPRINT)) {
            event.getPlayer().setSprinting(false);
        }
    }
}
