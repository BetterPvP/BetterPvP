package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Mob;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.adapters.CustomDamageAdapter;
import me.mykindos.betterpvp.core.combat.data.SoundProvider;
import me.mykindos.betterpvp.core.combat.events.CustomKnockbackEvent;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import me.mykindos.betterpvp.core.utilities.events.FetchNearbyEntityEvent;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Hits on and by mobs. */
@Singleton
public class MobCombat implements CustomDamageAdapter, Listener {

    private final Mobs mobs;

    @Inject
    MobCombat(Mobs mobs, DamageEventProcessor processor) {
        this.mobs = mobs;
        processor.registerCustomDamageAdapter(this);
    }

    @Override
    public boolean isValid(DamageEvent event) {
        return isMob(event.getDamager()) || mobs.find(event.getDamagee()).isPresent();
    }

    @Override
    public boolean processPreCustomDamage(DamageEvent event) {
        if (event.getDamager() != null) {
            mobs.find(event.getDamager()).ifPresent(mob -> shape(event, mob));
        }
        return true;
    }

    private static void shape(DamageEvent event, Mob mob) {
        if (mob.is(Hits.IGNORE_ARMOUR)) {
            event.excludeArmorReduction();
        }
        if (mob.is(Hits.WITHOUT_KNOCKBACK)) {
            event.setKnockback(false);
        }
        if (mob.is(Hits.LEAVE_NO_IMMUNITY)) {
            event.setDamageDelay(0);
            if (event.getLivingDamagee() != null) {
                event.getLivingDamagee().setNoDamageTicks(0);
            }
        }
    }

    @Override
    public boolean processCustomDamageAdapter(DamageEvent event) {
        final Mob mob = mobs.find(event.getDamagee()).orElse(null);
        if (mob == null) {
            return false;
        }
        if (event.getDamager() instanceof Player player) {
            // Golem only counts the game's own damage, which Core takes the place of
            mob.addThreat(player, event.getDamage());
            player.playSound(event.getDamagee().getLocation(), Sound.ENTITY_PLAYER_HURT, 0.6f, 0.8f);
        }
        return true;
    }

    /** Mobs make sounds of their own when they are hurt. */
    @EventHandler(priority = EventPriority.HIGHEST)
    void onDamage(DamageEvent event) {
        if (mobs.find(event.getDamagee()).isPresent()) {
            event.setSoundProvider(SoundProvider.NONE);
        }
    }

    @EventHandler
    void onKnockback(CustomKnockbackEvent event) {
        if (isMob(event.getDamagee())) {
            final AttributeInstance resistance = event.getDamagee().getAttribute(Attribute.KNOCKBACK_RESISTANCE);
            event.setMultiplier(1 - (resistance == null ? 0 : Math.clamp(resistance.getValue(), 0, 1)));
        }
    }

    /** A mob without a name is scenery, which abilities pass. */
    @EventHandler
    void onFetchEntity(FetchNearbyEntityEvent<?> event) {
        event.getEntities().removeIf(entity -> UtilFormat.stripColor(entity.getKey().getName()).isEmpty());
    }

    private boolean isMob(LivingEntity entity) {
        return entity != null && mobs.find(entity).isPresent();
    }
}
