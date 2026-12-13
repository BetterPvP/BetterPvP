package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.flameguard;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.modifiers.DamageOperator;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.damage;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.modifiers;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.wearing;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Flameguard armour cuts fire and lava damage, more for each piece")
class FlameguardRuneHandlerTest {

    private final FlameguardRune rune = new FlameguardRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final FlameguardRuneHandler handler = new FlameguardRuneHandler(rune, lookup);

    @ParameterizedTest(name = "{0}")
    @DisplayName("two pieces take 40% off every kind of fire")
    @EnumSource(value = EntityDamageEvent.DamageCause.class, names = {"FIRE", "FIRE_TICK", "CAMPFIRE", "LAVA"})
    void twoPiecesTakeFortyPercentOff(EntityDamageEvent.DamageCause cause) {
        final DamageEvent event = burn(wearing(mock(LivingEntity.class), socketed(lookup, rune), socketed(lookup, rune),
                plain()), cause);

        handler.onDamage(event);

        assertEquals(DamageOperator.MULTIPLIER, modifiers(event).getFirst().getDamageOperator());
        assertEquals(0.6, modifiers(event).getFirst().getDamageOperand(), 1e-9);
    }

    @Test
    @DisplayName("five or more pieces make the wearer immune, never healed")
    void mitigationStopsAtNothing() {
        final DamageEvent event = burn(wearing(mock(LivingEntity.class), socketed(lookup, rune), socketed(lookup, rune),
                socketed(lookup, rune), socketed(lookup, rune), socketed(lookup, rune), socketed(lookup, rune)),
                EntityDamageEvent.DamageCause.LAVA);

        handler.onDamage(event);

        assertEquals(0.0, modifiers(event).getFirst().getDamageOperand());
    }

    @Test
    @DisplayName("other damage, armour without the rune and a target with no equipment are left alone")
    void othersAreLeftAlone() {
        final DamageEvent fall = burn(wearing(mock(LivingEntity.class), socketed(lookup, rune)),
                EntityDamageEvent.DamageCause.FALL);
        final DamageEvent unruned = burn(wearing(mock(LivingEntity.class), plain()), EntityDamageEvent.DamageCause.FIRE);
        final DamageEvent bare = burn(mock(LivingEntity.class), EntityDamageEvent.DamageCause.FIRE);
        final DamageEvent notLiving = burn(null, EntityDamageEvent.DamageCause.FIRE);

        for (DamageEvent event : List.of(fall, unruned, bare, notLiving)) {
            handler.onDamage(event);
            assertEquals(List.of(), modifiers(event));
        }
    }

    private static DamageEvent burn(LivingEntity target, EntityDamageEvent.DamageCause cause) {
        final DamageEvent event = damage(null, target);
        when(event.getBukkitCause()).thenReturn(cause);
        return event;
    }
}
