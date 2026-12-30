package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.MobPotionEvent;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.lang.ref.WeakReference;
import java.util.Optional;

/** Has the poison of a mob's hit be Core's own, since the game's does no damage here and doesn't show in the health bar. */
@Singleton
public class MobPoison implements Listener {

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
        final LivingEntity mob = event.getMob().getEntity();
        final int level = potion.getAmplifier() + 1;
        final long length = potion.getDuration() * 50L;
        if (current(target).filter(poison -> holds(poison, level, length)).isPresent()) {
            return;
        }
        final EffectReceiveEvent given = effects.addEffect(target, mob, EffectTypes.POISON, "Mob poison", level, length, true, false, potion.hasParticles(), null);
        if (!given.isCancelled()) {
            // One that was there keeps who gave it
            current(target).ifPresent(poison -> poison.setApplier(new WeakReference<>(mob)));
        }
    }

    private Optional<Effect> current(LivingEntity target) {
        return effects.getEffect(target, EffectTypes.POISON, "Mob poison");
    }

    /**
     * Whether the poison that somebody has stays as it is, since the new one wouldn't do more in all. Getting it anew puts off
     * its next damage, so it has to be worth at least that.
     */
    private static boolean holds(Effect poison, int level, long length) {
        final int current = poison.getAmplifier();
        return damage(level, length) - damage(current, poison.getRemainingDuration()) < EffectTypes.POISON.getDamage(current);
    }

    private static double damage(int level, long length) {
        return EffectTypes.POISON.getDamage(level) * length / (EffectTypes.POISON.getInterval(level) * 1000);
    }
}
