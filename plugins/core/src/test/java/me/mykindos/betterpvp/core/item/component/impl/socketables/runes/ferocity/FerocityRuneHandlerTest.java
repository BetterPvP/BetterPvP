package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.ferocity;

import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.damage;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.holding;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Ferocity shortens the delay after each melee hit")
class FerocityRuneHandlerTest {

    private final FerocityRune rune = new FerocityRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final FerocityRuneHandler handler = new FerocityRuneHandler(rune, lookup);
    private final LivingEntity target = mock(LivingEntity.class);

    @Test
    @DisplayName("a melee hit with the rune waits 15% less")
    void meleeWaitsLess() {
        final DamageEvent event = damage(holding(mock(LivingEntity.class), socketed(lookup, rune)), target,
                DamageCauseCategory.MELEE);
        when(event.getDamageDelay()).thenReturn(400L);

        handler.onDamage(event);

        verify(event).setDamageDelay(340L);
    }

    @Test
    @DisplayName("ranged hits, weapons without the rune and hits from no one keep their delay")
    void othersKeepTheirDelay() {
        final DamageEvent ranged = damage(holding(mock(LivingEntity.class), socketed(lookup, rune)), target,
                DamageCauseCategory.RANGED);
        final DamageEvent unruned = damage(holding(mock(LivingEntity.class), plain()), target, DamageCauseCategory.MELEE);
        final DamageEvent unequipped = damage(mock(LivingEntity.class), target, DamageCauseCategory.MELEE);
        final DamageEvent nobody = damage(null, target, DamageCauseCategory.MELEE);

        for (DamageEvent event : List.of(ranged, unruned, unequipped, nobody)) {
            handler.onDamage(event);
            verify(event, never()).setDamageDelay(anyLong());
        }
    }
}
