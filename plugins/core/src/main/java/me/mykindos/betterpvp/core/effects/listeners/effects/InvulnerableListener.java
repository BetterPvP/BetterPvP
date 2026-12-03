package me.mykindos.betterpvp.core.effects.listeners.effects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

@Singleton
public class InvulnerableListener implements Listener {


    private final EffectManager effectManager;

    @Inject
    InvulnerableListener(EffectManager effectManager) {
        this.effectManager = effectManager;
    }


    @EventHandler(priority = EventPriority.LOWEST)
    public void entDamage(DamageEvent event) {
        if (event.getDamagee() instanceof Player damagee) {
            if (effectManager.hasEffect(damagee, EffectTypes.INVULNERABLE)) {
                event.setCancelled(true);
            }
        }
    }


}
