package me.mykindos.betterpvp.champions.item.projectile;

import lombok.Getter;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.listeners.DamageEventProcessor;
import me.mykindos.betterpvp.core.interaction.Interaction;
import me.mykindos.betterpvp.core.interaction.combat.InteractionDamageCause;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.utilities.model.projectile.Projectile;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import static me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory.MAGIC;
import static org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE;

@Getter
public class MeridianBeam extends Projectile {

    public static final String NAME = "Meridian Beam";
    private final double damage;
    private final Interaction interaction;
    private final DamageEventProcessor damageEventProcessor;

    public MeridianBeam(Player caster, final Location location, double hitboxSize, long expireTime, double damage,
                        Interaction interaction, DamageEventProcessor damageEventProcessor) {
        super(caster, hitboxSize, location, expireTime);
        this.damage = damage;
        this.interaction = interaction;
        this.damageEventProcessor = damageEventProcessor;
    }

    @Override
    protected void onTick() {
        for (Location point : interpolateLine()) {
            // Play travel particles
            final Color color = Math.random() > 0.5 ? Color.fromRGB(184, 56, 207) : Color.fromRGB(174, 52, 179);
            Particle.DUST.builder()
                    .location(point)
                    .count(1)
                    .speed(0.5)
                    .data(new Particle.DustOptions(color, 1.3f))
                    .receivers(60)
                    .spawn();
        }
    }

    @Override
    public void redirect(Vector vector) {
        super.redirect(vector);
        new SoundEffect(Sound.ENTITY_SHULKER_BULLET_HIT, 0f, 1f).play(location);
        new SoundEffect(Sound.ENTITY_SHULKER_BULLET_HIT, 2f, 1f).play(location);
    }

    @Override
    protected void onImpact(Location location, RayTraceResult result) {
        markForRemoval = true;
        final Entity entity = result.getHitEntity();
        if (entity instanceof ArmorStand || !(entity instanceof LivingEntity target)) {
            return;
        }

        final DamageEvent event = new DamageEvent(
                target,
                caster,
                caster,
                new InteractionDamageCause(interaction).withCategory(MAGIC).withBukkitCause(PROJECTILE),
                damage,
                NAME
        );
        damageEventProcessor.processDamageEvent(event);

        if (!event.isCancelled() && (caster != null && caster.isOnline())) {
            new SoundEffect(Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 2f, 0.5f).play(caster);
        }
    }
}
