package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.scorching;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import me.mykindos.betterpvp.core.listener.BPvPListener;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

@BPvPListener
@Singleton
public class ScorchingRuneHandler implements Listener {

    private final ScorchingRune scorchingRune;
    private final ComponentLookupService componentLookupService;

    @Inject
    ScorchingRuneHandler(ScorchingRune scorchingRune, ComponentLookupService lookupService) {
        this.scorchingRune = scorchingRune;
        this.componentLookupService = lookupService;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPostDamage(DamageEvent event) {
        if (!(event.getDamager() instanceof LivingEntity damager) || !(event.getDamagee() instanceof LivingEntity livingEntity)) {
            return; // Only handle player damage events
        }

        if (!event.getCause().getCategories().contains(DamageCauseCategory.MELEE)) {
            return; // Only handle melee attacks
        }

        final EntityEquipment equipment = damager.getEquipment();
        if (equipment == null) {
            return;
        }

        final ItemStack item = equipment.getItemInMainHand();
        final Optional<SocketableContainerComponent> container = componentLookupService.getComponent(item, SocketableContainerComponent.class);
        if (container.isEmpty()) {
            return; // No runes present
        }

        // Check if the scorching rune is present in the container
        if (!container.get().hasRune(scorchingRune)) {
            return; // Scorching rune not present
        }

        // Apply scorching effect
        final double chance = scorchingRune.getChance();
        if (Math.random() < chance) {
            final double seconds = scorchingRune.getDuration();
            final int ticks = (int) (seconds * 20); // Convert seconds to ticks
            livingEntity.setFireTicks(Math.max(livingEntity.getFireTicks(), ticks)); // Apply fire effect, ensuring it doesn't overwrite existing fire ticks
        }
    }
}
