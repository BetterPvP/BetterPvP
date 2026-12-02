package me.mykindos.betterpvp.core.effects.types.negative;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.cause.EnvironmentalDamageCause;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectContext;
import me.mykindos.betterpvp.core.effects.VanillaEffectType;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

public class DeathsCurseEffect extends VanillaEffectType {

    @Override
    public String getName() {
        return "Death's Curse";
    }

    @Override
    public boolean isNegative() {
        return true;
    }

    @Override
    public PotionEffectType getVanillaPotionType() {
        return PotionEffectType.WITHER;
    }

    @Override
    public void onTick(LivingEntity livingEntity, Effect effect, EffectContext context) {
        Particle.SOUL.builder()
                .location(livingEntity.getLocation().add(0, livingEntity.getHeight() / 2, 0))
                .count(1)
                .speed(0.01)
                .offset(0.5, 0.5, 0.5)
                .allPlayers()
                .spawn();

        final int currentTick = Bukkit.getCurrentTick();
        if (currentTick % 30 == 0) {
            new SoundEffect(Sound.ENTITY_VEX_AMBIENT, (float) Math.random(), (float) Math.random() + 0.3F).play(livingEntity.getLocation());
        }

        // Heartbeat
        int remaining = effect.getRemainingVanillaDuration();

        // Clamp to a sensible range: faster when less time remains
        int minInterval = 5;
        int maxInterval = 40;
        int heartbeatInterval = (int) Math.max(
                minInterval,
                (remaining / 20.0) * (maxInterval - minInterval) / (effect.getVanillaDuration() / 20.0) + minInterval
        );

        if (currentTick % heartbeatInterval == 0) {
            new SoundEffect(Sound.ENTITY_WARDEN_HEARTBEAT, 1.4f, 1).play(livingEntity);
        }
    }

    @Override
    public void onExpire(LivingEntity livingEntity, Effect effect, boolean notify, EffectContext context) {
        super.onExpire(livingEntity, effect, notify, context);
        // Only if the effect has expired
        if (effect.hasExpired()) {
            // Set the killer
            final LivingEntity entity = effect.getApplier().get();
            livingEntity.setKiller(entity instanceof Player player ? player : null);


            // Damage them
            final EnvironmentalDamageCause cause = new EnvironmentalDamageCause("deaths_curse",
                    "Death's Curse",
                    EntityDamageEvent.DamageCause.KILL,
                    true,
                    0L,
                    false);

            context.damageLogManager().add(livingEntity, new DamageLog(
                    entity, cause, Double.POSITIVE_INFINITY, new String[] { "Death's Curse" }
            ));

            UtilServer.runTaskLater(JavaPlugin.getPlugin(Core.class), () -> {
                livingEntity.setHealth(0);
            }, 1L);
        } else {
            if (notify) {
                UtilMessage.message(livingEntity, "core.prefix.deaths-curse", "core.effect.deaths_curse.expired");
            }
        }
    }

    @Override
    public String getDescription(int level) {
        return "<white>Death's Curse</white> will take the life of the target upon expiring.";
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean mustBeManuallyRemoved() {
        return true;
    }
}
