package me.mykindos.betterpvp.champions.combat.damage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.champions.combat.ChampionsCombatConfig;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

@Singleton
public class DamageListener implements Listener {

    private final TypedConfig<ChampionsCombatConfig> combatConfig;

    @Inject
    DamageListener(TypedConfig<ChampionsCombatConfig> combatConfig) {
        this.combatConfig = combatConfig;
    }

    @EventHandler (priority = EventPriority.LOWEST)
    public void onFallDamage(DamageEvent event) {
        if (event.isCancelled()) return;

        if(event.getBukkitCause() != EntityDamageEvent.DamageCause.FALL) return;
        if(event.getDamagee() instanceof Player) return;

        event.setDamage(event.getDamage() * combatConfig.get().getFallDamageMultiplier());
    }

}
