package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.vampirism;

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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// The healing itself goes through UtilPlayer, which loads server internals a unit test doesn't have, so only the
// hits that must not heal are checked here.
@DisplayName("Vampirism heals only on melee hits with its weapon")
class VampirismRuneHandlerTest {

    private final VampirismRune rune = new VampirismRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final VampirismRuneHandler handler = new VampirismRuneHandler(rune, lookup);
    private final LivingEntity target = mock(LivingEntity.class);

    @Test
    @DisplayName("ranged hits, hits on nothing living and weapons without the rune heal nothing")
    void othersHealNothing() {
        final LivingEntity archer = holding(mock(LivingEntity.class), socketed(lookup, rune));
        handler.onDamage(damage(archer, target, DamageCauseCategory.RANGED));
        handler.onDamage(damage(archer, null, DamageCauseCategory.MELEE));
        final LivingEntity unruned = holding(mock(LivingEntity.class), plain());
        handler.onDamage(damage(unruned, target, DamageCauseCategory.MELEE));
        final LivingEntity unequipped = mock(LivingEntity.class);
        handler.onDamage(damage(unequipped, target, DamageCauseCategory.MELEE));

        verify(archer, never()).heal(anyDouble(), any());
        verify(unruned, never()).heal(anyDouble(), any());
        verify(unequipped, never()).heal(anyDouble(), any());
    }
}
