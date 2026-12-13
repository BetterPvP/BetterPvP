package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.momentum;

import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Momentum shortens the delay between melee hits on the same target, up to a cap")
class MomentumRuneHandlerTest {

    private final MomentumRune rune = new MomentumRune(() -> null);
    private final ComponentLookupService lookup = mock(ComponentLookupService.class);
    private final MomentumRuneHandler handler = new MomentumRuneHandler(rune, lookup);
    private final ItemStack sword = mock(ItemStack.class);
    private final LivingEntity attacker = living();
    private final LivingEntity target = living();

    MomentumRuneHandlerTest() {
        final EntityEquipment equipment = mock(EntityEquipment.class);
        when(equipment.getItemInMainHand()).thenReturn(sword);
        when(attacker.getEquipment()).thenReturn(equipment);
        when(lookup.getComponent(sword, SocketableContainerComponent.class))
                .thenReturn(Optional.of(new SocketableContainerComponent(1, 1, List.of(rune))));
    }

    @Test
    @DisplayName("the first hit on a target is normal, and each hit after takes another 5% off, at most 30%")
    void eachHitTakesMoreOff() {
        final List<Long> delays = new ArrayList<>();
        for (int hit = 0; hit < 9; hit++) {
            delays.add(hit(attacker, target, DamageCauseCategory.MELEE));
        }

        assertEquals(List.of(400L, 380L, 360L, 340L, 320L, 300L, 280L, 280L, 280L), delays);
    }

    @Test
    @DisplayName("each target keeps its own count, and a new target starts again")
    void eachTargetCountsSeparately() {
        hit(attacker, target, DamageCauseCategory.MELEE);
        hit(attacker, target, DamageCauseCategory.MELEE);

        assertEquals(400L, hit(attacker, living(), DamageCauseCategory.MELEE));
        assertEquals(360L, hit(attacker, target, DamageCauseCategory.MELEE));
    }

    @Test
    @DisplayName("ranged hits and weapons without the rune don't count")
    void onlyMeleeWithTheRuneCounts() {
        hit(attacker, target, DamageCauseCategory.RANGED);
        assertEquals(400L, hit(attacker, target, DamageCauseCategory.RANGED));

        final ItemStack plain = mock(ItemStack.class);
        final LivingEntity unarmed = living();
        final EntityEquipment equipment = mock(EntityEquipment.class);
        when(equipment.getItemInMainHand()).thenReturn(plain);
        when(unarmed.getEquipment()).thenReturn(equipment);
        when(lookup.getComponent(plain, SocketableContainerComponent.class)).thenReturn(Optional.empty());
        hit(unarmed, target, DamageCauseCategory.MELEE);
        assertEquals(400L, hit(unarmed, target, DamageCauseCategory.MELEE));
    }

    @Test
    @DisplayName("the count is forgotten once the attacker or target is gone, or after a second without hitting")
    void theCountIsForgotten() throws InterruptedException {
        hit(attacker, target, DamageCauseCategory.MELEE);
        handler.tick();
        assertEquals(380L, hit(attacker, target, DamageCauseCategory.MELEE));

        when(target.isValid()).thenReturn(false);
        handler.tick();
        when(target.isValid()).thenReturn(true);
        assertEquals(400L, hit(attacker, target, DamageCauseCategory.MELEE));

        when(attacker.isValid()).thenReturn(false);
        handler.tick();
        when(attacker.isValid()).thenReturn(true);
        assertEquals(400L, hit(attacker, target, DamageCauseCategory.MELEE));

        Thread.sleep(1_100);
        handler.tick();
        assertEquals(400L, hit(attacker, target, DamageCauseCategory.MELEE));
    }

    private long hit(LivingEntity damager, LivingEntity damagee, DamageCauseCategory category) {
        final DamageCause cause = mock(DamageCause.class);
        when(cause.getCategories()).thenReturn(Set.of(category));
        final DamageEvent event = mock(DamageEvent.class);
        final long[] delay = {400};
        when(event.getDamager()).thenReturn(damager);
        when(event.isDamageeLiving()).thenReturn(true);
        when(event.getLivingDamagee()).thenReturn(damagee);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamageDelay()).thenAnswer(invocation -> delay[0]);
        doAnswer(invocation -> delay[0] = invocation.getArgument(0)).when(event).setDamageDelay(anyLong());
        handler.onDamage(event);
        return delay[0];
    }

    private static LivingEntity living() {
        final LivingEntity entity = mock(LivingEntity.class);
        when(entity.getUniqueId()).thenReturn(UUID.randomUUID());
        when(entity.isValid()).thenReturn(true);
        return entity;
    }
}
