package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.scorching;

import me.mykindos.betterpvp.core.combat.cause.DamageCauseCategory;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.damage;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.holding;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Scorching sometimes sets the target of a melee hit on fire")
class ScorchingRuneHandlerTest {

    private final ScorchingRune rune = new ScorchingRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final ScorchingRuneHandler handler = new ScorchingRuneHandler(rune, lookup);

    @Test
    @DisplayName("over many hits some light the target for two and a half seconds, never shortening a longer burn")
    void someHitsLightTheTarget() {
        final LivingEntity attacker = holding(mock(LivingEntity.class), socketed(lookup, rune));
        final LivingEntity target = mock(LivingEntity.class);
        final LivingEntity burning = mock(LivingEntity.class);
        when(burning.getFireTicks()).thenReturn(200);

        // A 30% chance misses 200 times in a row about once in 10^31 runs.
        for (int hit = 0; hit < 200; hit++) {
            handler.onPostDamage(damage(attacker, target, DamageCauseCategory.MELEE));
            handler.onPostDamage(damage(attacker, burning, DamageCauseCategory.MELEE));
        }

        verify(target, atLeastOnce()).setFireTicks(50);
        verify(burning, atLeastOnce()).setFireTicks(200);
        verify(burning, never()).setFireTicks(50);
    }

    @Test
    @DisplayName("ranged hits, weapons without the rune and hits from no one never light anyone")
    void othersNeverLight() {
        final LivingEntity target = mock(LivingEntity.class);
        for (int hit = 0; hit < 50; hit++) {
            handler.onPostDamage(damage(holding(mock(LivingEntity.class), socketed(lookup, rune)), target,
                    DamageCauseCategory.RANGED));
            handler.onPostDamage(damage(holding(mock(LivingEntity.class), plain()), target, DamageCauseCategory.MELEE));
            handler.onPostDamage(damage(mock(LivingEntity.class), target, DamageCauseCategory.MELEE));
            handler.onPostDamage(damage(null, target, DamageCauseCategory.MELEE));
        }

        verify(target, never()).setFireTicks(anyInt());
    }
}
