package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Anima;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.ReadyAction;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.Core;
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
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.server.ServerLoadEvent;

import java.util.Optional;

/** Hits on and by mobs. */
@Singleton
public class MobCombat implements CustomDamageAdapter, Listener {

    private final Core core;
    private final Mobs mobs;
    private final Provider<Optional<Anima>> anima;

    @Inject
    MobCombat(Core core, Mobs mobs, Provider<Optional<Anima>> anima, DamageEventProcessor processor) {
        this.core = core;
        this.mobs = mobs;
        this.anima = anima;
        processor.registerCustomDamageAdapter(this);
    }

    @Override
    public boolean isValid(DamageEvent event) {
        return isMob(event.getDamager()) || mobs.find(event.getDamagee()).isPresent();
    }

    /** The delay of the hit before stays as it was, so that it holds off the next one that isn't quick. */
    @Override
    public boolean ignoresDelay(DamageEvent event) {
        final Mob mob = damager(event);
        return mob != null && hit(event, mob).filter(ReadyAction.Hurt::isQuick).isPresent();
    }

    @Override
    public boolean processPreCustomDamage(DamageEvent event) {
        final Mob mob = damager(event);
        if (mob != null && !shape(event, mob)) {
            return false;
        }
        return weigh(event);
    }

    /**
     * A mob says how much of a hit counts, and answers one that it blocks. That is before the event, since what listeners do
     * for a hit, such as life for whoever hit, isn't for a blocked one. So a mob also blocks one that a listener would cancel.
     */
    private boolean weigh(DamageEvent event) {
        if (event.getLivingDamagee() == null || mobs.find(event.getDamagee()).isEmpty()) {
            return true;
        }
        event.setShare(anima.get().orElseThrow().weighDamage(event.getLivingDamagee(), event.getCause().getBukkitCause(), source(event)));
        return event.getShare() > 0;
    }

    /** What the hit of a mob has of its own. False when it doesn't get to whom it is on. */
    private static boolean shape(DamageEvent event, Mob mob) {
        if (mob.is(Hits.SPARE_BLOCKING) && event.getDamagee() instanceof Player player && player.isBlocking()) {
            return false;
        }
        if (isBehindWall(event, mob)) {
            return false;
        }
        follow(event, mob);
        return true;
    }

    /**
     * An attack that began in the open can end when its target is already around a corner. Fire that it lit goes on, and the
     * game stops explosions by itself. A shot of the mob goes where it was sent, wherever the mob is by then. For a hit that
     * walls stop, Golem has looked already, from the place of the hit and not from the eyes.
     */
    private static boolean isBehindWall(DamageEvent event, Mob mob) {
        return event.getDamagee() instanceof Player player && event.getProjectile() == null
                && event.getBukkitCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && !mob.is(Hits.REACH_UNSEEN) && hit(event, mob).filter(hit -> hit.isShot() || hit.isWalled()).isEmpty()
                && !mob.getEntity().hasLineOfSight(player);
    }

    private Mob damager(DamageEvent event) {
        return event.getDamager() == null ? null : mobs.find(event.getDamager()).orElse(null);
    }

    /** The hit of the mob's own steps that this is, if any. Fire that it lit is none. */
    private static Optional<ReadyAction.Hurt> hit(DamageEvent event, Mob mob) {
        return event.getLivingDamagee() == null || event.getBukkitCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK ? Optional.empty() : mob.getHit(event.getLivingDamagee());
    }

    private static void follow(DamageEvent event, Mob mob) {
        hit(event, mob).ifPresent(hit -> {
            if (hit.isPiercing()) {
                event.excludeArmorReduction();
            }
            if (hit.isWithoutKnockback()) {
                event.setKnockback(false);
            }
            if (hit.isQuick()) {
                event.setDamageDelay(0);
            }
        });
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
        if (event.getLivingDamagee() != null) {
            // Golem only sees the game's own damage, which Core takes the place of
            anima.get().ifPresent(golem -> golem.countDamage(event.getLivingDamagee(), event.getCause().getBukkitCause(), source(event), Math.max(0, event.getModifiedDamage())));
        }
        if (mobs.find(event.getDamagee()).isEmpty()) {
            return false;
        }
        if (event.getDamager() instanceof Player player) {
            player.playSound(event.getDamagee().getLocation(), Sound.ENTITY_PLAYER_HURT, 0.6f, 0.8f);
        }
        return true;
    }

    /** The source of an event names whoever did it only when the game made it, and listeners can change who that is. */
    private static DamageSource source(DamageEvent event) {
        final LivingEntity damager = event.getDamager();
        // One that nobody did names whoever is hit, who would then seem to have done it from right there
        if (damager == null && event.getDamagee().equals(event.getDamageSource().getCausingEntity())) {
            return DamageSource.builder(event.getDamageSource().getDamageType()).build();
        }
        if (damager == null || damager.equals(event.getDamageSource().getCausingEntity())) {
            return event.getDamageSource();
        }
        return DamageSource.builder(event.getDamageSource().getDamageType())
                .withCausingEntity(damager)
                .withDirectEntity(event.getDirectEntity() == null ? damager : event.getDirectEntity())
                .build();
    }

    /** Golem only starts after Core. From then on it leaves the game's damage as it is, since what a mob takes would count twice. */
    @EventHandler
    void onServerLoad(ServerLoadEvent event) {
        anima.get().ifPresent(golem -> golem.replaceDamage(core));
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
