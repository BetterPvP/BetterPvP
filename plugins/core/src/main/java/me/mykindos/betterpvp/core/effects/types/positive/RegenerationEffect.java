package me.mykindos.betterpvp.core.effects.types.positive;

import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectContext;
import me.mykindos.betterpvp.core.effects.VanillaEffectType;
import me.mykindos.betterpvp.core.utilities.UtilEffect;
import me.mykindos.betterpvp.core.utilities.UtilEntity;
import me.mykindos.betterpvp.core.utilities.UtilFormat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.WeakHashMap;

public class RegenerationEffect extends VanillaEffectType {

    public final Map<LivingEntity, Long> lastHeal = new WeakHashMap<>();

    @Override
    public String getName() {
        return "Regeneration";
    }

    @Override
    public boolean isNegative() {
        return false;
    }

    @Override
    public PotionEffectType getVanillaPotionType() {
        return PotionEffectType.REGENERATION;
    }

    @Override
    public String getDescription(int level) {
        //https://minecraft.wiki/w/Regeneration
        int ticks = (int) Math.max(Math.floor((50d/((level - 1)^2))), 1);
        double seconds = ticks / 20d;
        return "<white>" + getName() + " " + UtilFormat.getRomanNumeral(level) + "</white> increases health by an additional <stat>5</stat>% every <val>" + UtilFormat.formatNumber(seconds, 3) + "</val> seconds";
    }

    @Override
    public void onReceive(LivingEntity livingEntity, Effect effect, EffectContext context) {
        UtilEffect.sendPacketPotionEffect(livingEntity, PotionEffectType.REGENERATION, effect.getAmplifier() - 1, effect.getVanillaDuration(), false, effect.isShowParticles(), true);
    }

    @Override
    public void onExpire(LivingEntity livingEntity, Effect effect, boolean notify, EffectContext context) {
        UtilEffect.sendPacketPotionEffectRemove(livingEntity, PotionEffectType.REGENERATION);
    }

    @Override
    public void checkActive(LivingEntity livingEntity, Effect effect, EffectContext context) {
        UtilEffect.sendPacketPotionEffect(livingEntity, PotionEffectType.REGENERATION, effect.getAmplifier() - 1, effect.getRemainingVanillaDuration(), false, effect.isShowParticles(), true);
    }

    @Override
    public void onTick(LivingEntity livingEntity, Effect effect, EffectContext context) {
        super.onTick(livingEntity, effect, context);

        Long lastHealTime = lastHeal.computeIfAbsent(livingEntity, k -> 0L);
        if (lastHealTime - System.currentTimeMillis() <= 0) {
            final double maxHealth = context.entityHealthService().getMaxHealth(livingEntity);
            double actualHeal = UtilEntity.health(livingEntity, maxHealth * 0.05, EntityRegainHealthEvent.RegainReason.MAGIC_REGEN);


            if (actualHeal > 0) {
                //only increment stat if actually healing
                if (effect.getApplier() instanceof Player applier) {
                    if (!applier.getUniqueId().equals(livingEntity.getUniqueId())) {
                        //if applier does not equal target, applier might be offline
                        context.clientManager().search().offline(applier.getUniqueId()).thenAccept(applierOptional ->
                                applierOptional.ifPresent(applierClient -> applierClient.getStatContainer().incrementStat(ClientStat.REGENERATION_EFFECT_TO_OTHERS, actualHeal)
                                )
                        );
                    } else {
                        context.clientManager().search().online(applier).getStatContainer().incrementStat(ClientStat.REGENERATION_EFFECT_SELF, actualHeal);
                    }
                }
                if (livingEntity instanceof Player target) {
                    LivingEntity applier = effect.getApplier().get();
                    if (!(applier != null && applier.getUniqueId().equals(target.getUniqueId()))) {
                        context.clientManager().search().online(target).getStatContainer().incrementStat(ClientStat.REGENERATION_EFFECT_FROM_OTHERS,actualHeal);
                    }
                }
            }

            lastHeal.put(livingEntity, (long) (System.currentTimeMillis() + Math.max(1, Math.floor((50 / Math.pow(2, effect.getAmplifier() -1)))) * 50));
        }
    }
}

