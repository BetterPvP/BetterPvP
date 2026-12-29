package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.MobPotionEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Optional;

/** Has the poison of a mob's hit be Core's own, since the game's does no damage here and doesn't show in the health bar. */
@Singleton
public class MobPoison implements Listener {

    private static final String NAME = "Mob poison";
    private static final long TICK = 50;

    private final EffectManager effects;

    @Inject
    MobPoison(EffectManager effects) {
        this.effects = effects;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    void onPotion(MobPotionEvent event) {
        final PotionEffect potion = event.getEffect();
        if (potion.getType() != PotionEffectType.POISON) {
            return;
        }
        event.setCancelled(true);
        final LivingEntity target = event.getTarget();
        final int level = potion.getAmplifier() + 1;
        final long length = potion.getDuration() * TICK;
        final Optional<Effect> before = effects.getEffect(target, EffectTypes.POISON, NAME).filter(poison -> poison.getAmplifier() >= level);
        if (before.isPresent()) {
            // Getting it anew would put off its next damage each time
            before.get().setLength(Math.max(length, before.get().getRemainingDuration()));
        } else {
            effects.addEffect(target, event.getMob().getEntity(), EffectTypes.POISON, NAME, level, length, true, false, potion.hasParticles(), null);
        }
    }
}
