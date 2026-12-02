package me.mykindos.betterpvp.core.effects.listeners.effects;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Objects;

@Singleton
public class ImmuneListener implements Listener {

    private final EffectManager effectManager;

    @Inject
    ImmuneListener(EffectManager effectManager) {
        this.effectManager = effectManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onImmuneToNegativity(EffectReceiveEvent event) {
        final EffectType type = event.getEffect().getEffectType();
        if (!type.isNegative()) return;
        final Effect effect = event.getEffect();
        //self applied negative effects should be applied
        if (Objects.equals(effect.getApplier().get(), event.getTarget())) return;
        if (effectManager.hasEffect(event.getTarget(), EffectTypes.IMMUNE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onReceiveImmuneToEffect(EffectReceiveEvent event) {
        if (event.isCancelled()) return;
        if (event.getEffect().getEffectType() == EffectTypes.IMMUNE) {
            effectManager.removeNegativeEffects(event.getTarget());
        }
    }

}
