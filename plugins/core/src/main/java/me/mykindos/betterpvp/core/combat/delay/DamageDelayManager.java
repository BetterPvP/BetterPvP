package me.mykindos.betterpvp.core.combat.delay;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.framework.updater.UpdateEvent;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages damage delays to prevent spam damage
 */
@Singleton
@CustomLog
public class DamageDelayManager {
    
    private final EffectManager effectManager;
    private final Map<DelayKey, DelayData> activeDelays = new ConcurrentHashMap<>();
    
    @Inject
    public DamageDelayManager(EffectManager effectManager) {
        this.effectManager = effectManager;
    }
    
    /**
     * Checks if an entity can deal damage to another entity
     * @param damager the entity dealing damage (can be null for environmental damage)
     * @param damagee the entity taking damage
     * @param cause the damage cause
     * @return true if damage can be dealt
     */
    public boolean canDealDamage(@Nullable Entity damager, Entity damagee, DamageCause cause) {
        DelayKey key = new DelayKey(
            damagee.getUniqueId(),
            damager != null ? damager.getUniqueId() : null,
            cause
        );
        
        DelayData delayData = activeDelays.get(key);
        if (delayData == null) {
            return true;
        }
        
        return UtilTime.elapsed(delayData.getTimestamp(), delayData.getDuration());
    }
    
    /**
     * Adds a damage delay for the specified entities and cause
     * @param damager the entity dealing damage (can be null)
     * @param damagee the entity taking damage
     * @param cause the damage cause
     * @param duration the delay duration in milliseconds
     */
    public void addDelay(@Nullable Entity damager, Entity damagee, DamageCause cause, long duration) {
        if (duration <= 0) {
            return; // Two hits can be in the same millisecond
        }
        DelayKey key = new DelayKey(
            damagee.getUniqueId(),
            damager != null ? damager.getUniqueId() : null,
            cause
        );
        
        DelayData delayData = new DelayData(System.currentTimeMillis(), duration);
        activeDelays.put(key, delayData);
        
        log.debug("Added damage delay: {} -> {} for {} ms", 
                 damager != null ? damager.getName() : "Environment", 
                 damagee.getName(), duration).submit();
    }
    
    /**
     * Applies effect modifiers to damage delay (attack speed, concussion, etc.)
     * @param event the damage event to modify
     */
    public void applyEffectModifiers(DamageEvent event) {
        if (event.getDamageDelay() <= 0 || event.getDamager() == null) {
            return;
        }
        
        long originalDelay = event.getDamageDelay();

        // Apply attack speed effect (reduces delay)
        effectManager.getEffect(event.getDamager(), EffectTypes.ATTACK_SPEED).ifPresent(effect -> {
            double reduction = effect.getAmplifier() / 100.0;
            long newDelay = (long) (originalDelay * (1 - reduction));
            event.setDamageDelay(newDelay);
        });
        
        // Apply concussion effect (increases delay)
        effectManager.getEffect(event.getDamager(), EffectTypes.CONCUSSED).ifPresent(effect -> {
            LivingEntity concussedPlayer = effect.getApplier().get();
            if (concussedPlayer != null) {
                concussedPlayer.getWorld().playSound(concussedPlayer.getLocation(), Sound.ENTITY_GOAT_LONG_JUMP, 2.0F, 1.0F);
                
                double increase = effect.getAmplifier() * 0.25;
                long newDelay = (long) (event.getDamageDelay() * (1 + increase));
                event.setDamageDelay(newDelay);
            }
        });
    }
    
    /**
     * Pre-event phase: checks whether the damage is currently gated by an active delay.
     * Must be called BEFORE the DamageEvent is fired, using the damager as it stands at
     * that point (may still be null for skill-applied environmental damage).
     *
     * @param event the damage event
     * @return true if the damage should proceed to the event call, false if blocked by delay
     */
    public boolean processPreEventDelay(DamageEvent event) {
        return canDealDamage(event.getDamager(), event.getDamagee(), event.getCause());
    }

    /**
     * Post-event phase: sets default delays, applies effect modifiers, and re-checks the
     * delay with the <em>resolved</em> damager (which may have been set by a listener during
     * the event call, e.g. Ice Prison assigning the caster as damager).
     * <p>
     * If the damager changed during the event the resolved damager key is also checked so
     * that an existing delay registered under that key correctly blocks the hit.
     *
     * @param event       the damage event (damager may now differ from {@code preDamager})
     * @param preDamager  the damager that was present before the event was fired
     * @return true if the damage should proceed to finalisation, false if blocked
     */
    public boolean processPostEventDelay(DamageEvent event, @Nullable Entity preDamager) {
        // If the damager was resolved/changed during the event, check the new key too.
        Entity resolvedDamager = event.getDamager();
        if (resolvedDamager != preDamager) {
            if (!canDealDamage(resolvedDamager, event.getDamagee(), event.getCause())) {
                return false;
            }
        }

        // Apply effect modifiers now that the real damager is known
        applyEffectModifiers(event);

        return true;
    }

    /**
     * Gets the remaining delay for a specific damage combination
     * @param damager the damager (can be null)
     * @param damagee the damagee
     * @param cause the damage cause
     * @return the remaining delay in milliseconds, or 0 if no delay
     */
    public long getRemainingDelay(@Nullable Entity damager, Entity damagee, DamageCause cause) {
        DelayKey key = new DelayKey(
            damagee.getUniqueId(),
            damager != null ? damager.getUniqueId() : null,
            cause
        );
        
        DelayData delayData = activeDelays.get(key);
        if (delayData == null) {
            return 0;
        }
        
        long elapsed = System.currentTimeMillis() - delayData.getTimestamp();
        long remaining = delayData.getDuration() - elapsed;
        
        return Math.max(0, remaining);
    }
    
    /**
     * Clears all delays for a specific entity
     * @param entity the entity to clear delays for
     */
    public void clearDelaysForEntity(Entity entity) {
        UUID entityId = entity.getUniqueId();
        
        activeDelays.entrySet().removeIf(entry -> {
            DelayKey key = entry.getKey();
            return entityId.equals(key.getDamageeId()) || entityId.equals(key.getDamagerId());
        });
        
        log.debug("Cleared all delays for entity: {}", entity.getName()).submit();
    }
    
    /**
     * Cleans up expired delays
     */
    @UpdateEvent
    public void cleanupExpiredDelays() {
        activeDelays.entrySet().removeIf(entry -> {
            DelayData delayData = entry.getValue();
            final Entity damagee = Bukkit.getEntity(entry.getKey().getDamageeId());
            final boolean elapsed = UtilTime.elapsed(delayData.getTimestamp(), delayData.getDuration());
            if (elapsed || damagee == null || !damagee.isValid()) {
                return true;
            }
            return false;
        });
    }
}
