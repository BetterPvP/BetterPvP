package me.mykindos.betterpvp.core.item.component.impl.socketables;

import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.modifiers.DamageModifier;
import me.mykindos.betterpvp.core.combat.modifiers.impl.GenericModifier;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Builds the entities, items and damage events the rune and gem handler tests share. Items are mocks that the
 * lookup service answers for, so a test only says which runes each item carries.
 */
public final class RuneFixtures {

    private RuneFixtures() {
    }

    /**
     * A lookup service that finds no rune container on any item until told otherwise.
     */
    public static ComponentLookupService lookup() {
        final ComponentLookupService lookup = mock(ComponentLookupService.class);
        when(lookup.getComponent(any(), any())).thenReturn(Optional.empty());
        return lookup;
    }

    /**
     * An item that carries the given runes, as the lookup service reads it.
     */
    public static ItemStack socketed(ComponentLookupService lookup, Socketable... socketables) {
        final ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(Material.IRON_SWORD);
        when(lookup.getComponent(item, SocketableContainerComponent.class)).thenReturn(Optional.of(
                new SocketableContainerComponent(socketables.length, socketables.length, List.of(socketables))));
        return item;
    }

    /**
     * An item without a rune container.
     */
    public static ItemStack plain() {
        final ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(Material.IRON_SWORD);
        return item;
    }

    public static <T extends LivingEntity> T holding(T entity, ItemStack mainHand, ItemStack... armour) {
        final EntityEquipment equipment = mock(EntityEquipment.class);
        when(equipment.getItemInMainHand()).thenReturn(mainHand);
        when(equipment.getArmorContents()).thenReturn(armour);
        when(entity.getEquipment()).thenReturn(equipment);
        return entity;
    }

    public static <T extends LivingEntity> T wearing(T entity, ItemStack... armour) {
        return holding(entity, plain(), armour);
    }

    public static DamageEvent damage(LivingEntity damager, LivingEntity damagee, DamageCauseCategory... categories) {
        final DamageCause cause = mock(DamageCause.class);
        when(cause.getCategories()).thenReturn(Set.of(categories));
        final DamageEvent event = mock(DamageEvent.class);
        when(event.getDamager()).thenReturn(damager);
        when(event.getDamagee()).thenReturn(damagee);
        when(event.isDamageeLiving()).thenReturn(damagee != null);
        when(event.getLivingDamagee()).thenReturn(damagee);
        when(event.getCause()).thenReturn(cause);
        return event;
    }

    /**
     * The modifiers a handler added to a mocked damage event, in order.
     */
    public static List<GenericModifier> modifiers(DamageEvent event) {
        final boolean any = mockingDetails(event).getInvocations().stream()
                .anyMatch(invocation -> invocation.getMethod().getName().equals("addModifier"));
        if (!any) {
            return List.of();
        }
        final ArgumentCaptor<DamageModifier> captor = ArgumentCaptor.forClass(DamageModifier.class);
        verify(event, atLeast(1)).addModifier(captor.capture());
        return captor.getAllValues().stream().map(GenericModifier.class::cast).toList();
    }
}
