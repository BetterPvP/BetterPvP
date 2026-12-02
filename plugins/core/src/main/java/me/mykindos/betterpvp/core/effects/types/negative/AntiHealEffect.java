package me.mykindos.betterpvp.core.effects.types.negative;

import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectContext;
import me.mykindos.betterpvp.core.effects.VanillaEffectType;
import me.mykindos.betterpvp.core.utilities.UtilMessage;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffectType;

public class AntiHealEffect extends VanillaEffectType {

    @Override
    public String getName() {
        return "Anti Heal";
    }

    @Override
    public boolean isNegative() {
        return true;
    }

    @Override
    public PotionEffectType getVanillaPotionType() {
        return PotionEffectType.INFESTED;
    }

    @Override
    public void onExpire(LivingEntity livingEntity, Effect effect, boolean notify, EffectContext context) {
        super.onExpire(livingEntity, effect, notify, context);
        UtilMessage.message(livingEntity, "core.prefix.anti-heal", "core.effect.antiheal.expired");
    }

    @Override
    public String getDescription(int level) {
        return "<white>" + getName() + "<reset> stops you from being able to regenerate health";
    }

    @Override
    public void onTick(LivingEntity livingEntity, Effect effect, EffectContext context) {
        super.onTick(livingEntity, effect, context);

        Location entityLoc = livingEntity.getLocation();
        livingEntity.getWorld().spawnParticle(Particle.GLOW, entityLoc, 1, 0.4, 0.4, 0.4, 0);
    }
}