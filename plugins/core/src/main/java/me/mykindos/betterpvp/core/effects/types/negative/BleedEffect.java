package me.mykindos.betterpvp.core.effects.types.negative;

import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectContext;
import me.mykindos.betterpvp.core.effects.VanillaEffectType;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.UtilTime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.util.TriState;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BleedEffect extends VanillaEffectType {

    private final Map<UUID, Long> lastBleedTimes = new HashMap<>();

    @Override
    public String getName() {
        return "Bleed";
    }

    @Override
    public boolean isNegative() {
        return true;
    }

    @Override
    public PotionEffectType getVanillaPotionType() {
        return PotionEffectType.BAD_OMEN;
    }

    @Override
    public void onTick(LivingEntity livingEntity, Effect effect, EffectContext context) {
        super.onTick(livingEntity, effect, context);

        if (!livingEntity.hasPotionEffect(PotionEffectType.BAD_OMEN)) return;

        long currentTime = System.currentTimeMillis();
        long lastBleedTime = lastBleedTimes.computeIfAbsent(livingEntity.getUniqueId(), uuid -> currentTime - 950); // Delay 1 tick

        if (UtilTime.elapsed(lastBleedTime, 1000)) {
            // Apply damage to any LivingEntity (including players)

            var cde = new DamageEvent(livingEntity,
                    effect.getApplier().get(),
                    null,
                    new VanillaDamageCause(EntityDamageEvent.DamageCause.MAGIC).withTrueDamage(TriState.FALSE),
                    2.0,
                    "Bleed");
            context.damageEventProcessor().processDamageEvent(cde);

            livingEntity.getWorld().playSound(livingEntity.getLocation().add(0, 1, 0), Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 2f);
            livingEntity.getWorld().playEffect(livingEntity.getLocation().add(0, 1, 0), org.bukkit.Effect.DESTROY_BLOCK, Material.REDSTONE_BLOCK.createBlockData());

            lastBleedTimes.put(livingEntity.getUniqueId(), currentTime);
        }
    }

    @Override
    public void onExpire(LivingEntity livingEntity, Effect effect, boolean notify, EffectContext context) {
        super.onExpire(livingEntity, effect, notify, context);
        lastBleedTimes.remove(livingEntity.getUniqueId());
    }

    @Override
    public String getDescription(int level) {
        return "<white>" + getName() + "</white> deals <val>2.0</val> damage per second";
    }


    @Override
    public String getGenericDescription() {
        return "<white>" + getName() + "</white> deals <green>2.0</green> damage per second";
    }

    @Override
    public Component getGenericDescriptionComponent() {
        return Translations.component("core.effect.bleed.generic",
                Component.text(getName(), NamedTextColor.WHITE),
                Component.text("2.0", NamedTextColor.GREEN));
    }
}