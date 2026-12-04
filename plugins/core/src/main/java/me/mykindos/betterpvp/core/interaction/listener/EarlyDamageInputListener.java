package me.mykindos.betterpvp.core.interaction.listener;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.interaction.context.InputMeta;
import me.mykindos.betterpvp.core.interaction.input.EarlyDamageInputs;
import me.mykindos.betterpvp.core.interaction.source.ActorChainRegistry;
import me.mykindos.betterpvp.core.interaction.source.InteractionDispatcher;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Fires {@link EarlyDamageInputs} at their own priorities, to the actor's own chains. With no actor chain provider
 * registered, each handler returns at once.
 */
@Singleton
public class EarlyDamageInputListener implements Listener {

    private final InteractionDispatcher dispatcher;
    private final ActorChainRegistry registry;

    @Inject
    EarlyDamageInputListener(InteractionDispatcher dispatcher, ActorChainRegistry registry) {
        this.dispatcher = dispatcher;
        this.registry = registry;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLow(DamageEvent event) {
        fire(event, EventPriority.LOW);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onNormal(DamageEvent event) {
        fire(event, EventPriority.NORMAL);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHigh(DamageEvent event) {
        fire(event, EventPriority.HIGH);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHighest(DamageEvent event) {
        fire(event, EventPriority.HIGHEST);
    }

    void fire(@NotNull DamageEvent event, @NotNull EventPriority priority) {
        if (registry.isEmpty()) {
            return;
        }

        final LivingEntity damager = event.getDamager();
        if (damager != null) {
            dispatcher.dispatchToActorChains(damager, EarlyDamageInputs.of(true, priority), mainHand(damager), c -> {
                c.set(InputMeta.DAMAGE_EVENT, event);
                c.set(InputMeta.DAMAGE_AMOUNT, event.getDamage());
                c.set(InputMeta.DAMAGER, damager);
                if (event.isDamageeLiving()) {
                    c.set(InputMeta.TARGET, Objects.requireNonNull(event.getLivingDamagee()));
                }
            });
        }

        // A listener before this one may have cancelled it for the damagee's chains
        if (event.isCancelled() || !event.isDamageeLiving()) {
            return;
        }
        final LivingEntity damagee = Objects.requireNonNull(event.getLivingDamagee());
        dispatcher.dispatchToActorChains(damagee, EarlyDamageInputs.of(false, priority), mainHand(damagee), c -> {
            c.set(InputMeta.DAMAGE_EVENT, event);
            c.set(InputMeta.DAMAGE_AMOUNT, event.getDamage());
            c.set(InputMeta.TARGET, damagee);
            if (damager != null) {
                c.set(InputMeta.DAMAGER, damager);
            }
        });
    }

    private static @Nullable ItemStack mainHand(@NotNull LivingEntity entity) {
        final EntityEquipment equipment = entity.getEquipment();
        return equipment == null ? null : equipment.getItemInMainHand();
    }
}
