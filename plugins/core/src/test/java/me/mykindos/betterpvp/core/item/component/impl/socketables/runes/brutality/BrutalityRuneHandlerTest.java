package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.brutality;

import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.combat.modifiers.ModifierType;
import me.mykindos.betterpvp.core.combat.modifiers.impl.GenericModifier;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Snowball;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.damage;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.holding;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.modifiers;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Brutality adds flat damage to melee hits from its weapon and to arrows shot from its bow")
class BrutalityRuneHandlerTest {

    private final BrutalityRune rune = new BrutalityRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final BrutalityRuneHandler handler = new BrutalityRuneHandler(rune, lookup);
    private final LivingEntity target = mock(LivingEntity.class);

    @Test
    @DisplayName("a melee hit with the rune deals one more damage, labelled as a rune")
    void meleeHitsDealMore() {
        final DamageEvent event = damage(holding(mock(LivingEntity.class), socketed(lookup, rune)), target,
                DamageCauseCategory.MELEE);

        handler.onDamage(event);

        final GenericModifier modifier = modifiers(event).getFirst();
        assertEquals(rune.getName(), modifier.getName());
        assertEquals(ModifierType.RUNE, modifier.getType());
        assertEquals(DamageOperator.FLAT, modifier.getDamageOperator());
        assertEquals(1.0, modifier.getDamageOperand());
    }

    @Test
    @DisplayName("an arrow counts the bow it was shot from, and other projectiles don't count")
    void arrowsUseTheirBow() {
        final ItemStack bow = socketed(lookup, rune);
        final Arrow arrow = mock(Arrow.class);
        when(arrow.getWeapon()).thenReturn(bow);
        final DamageEvent shot = damage(holding(mock(LivingEntity.class), plain()), target, DamageCauseCategory.RANGED);
        when(shot.getProjectile()).thenReturn(arrow);
        handler.onDamage(shot);
        assertEquals(1, modifiers(shot).size());

        final DamageEvent thrown = damage(holding(mock(LivingEntity.class), bow), target, DamageCauseCategory.RANGED);
        when(thrown.getProjectile()).thenReturn(mock(Snowball.class));
        handler.onDamage(thrown);
        assertEquals(List.of(), modifiers(thrown));
    }

    @Test
    @DisplayName("no rune, a non-combat cause, no attacker or no living target add nothing")
    void otherHitsAddNothing() {
        final DamageEvent unruned = damage(holding(mock(LivingEntity.class), plain()), target, DamageCauseCategory.MELEE);
        final DamageEvent fall = damage(holding(mock(LivingEntity.class), socketed(lookup, rune)), target);
        final DamageEvent environment = damage(null, target, DamageCauseCategory.MELEE);
        final DamageEvent noTarget = damage(holding(mock(LivingEntity.class), socketed(lookup, rune)), null,
                DamageCauseCategory.MELEE);
        final DamageEvent unequipped = damage(mock(LivingEntity.class), target, DamageCauseCategory.MELEE);

        for (DamageEvent event : List.of(unruned, fall, environment, noTarget, unequipped)) {
            handler.onDamage(event);
            assertEquals(List.of(), modifiers(event));
        }
    }
}
