package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.recovery;

import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.wearing;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

@DisplayName("Recovery armour adds to the health a full hunger bar regenerates")
class RecoveryRuneHandlerTest {

    private final RecoveryRune rune = new RecoveryRune(() -> null);
    private final ComponentLookupService lookup = lookup();
    private final RecoveryRuneHandler handler = new RecoveryRuneHandler(rune, lookup);

    @Test
    @DisplayName("each piece adds 0.3 health to natural regeneration")
    void eachPieceAdds() {
        final LivingEntity wearer = wearing(mock(LivingEntity.class), socketed(lookup, rune), socketed(lookup, rune),
                plain());

        assertEquals(1.6, heal(wearer, EntityRegainHealthEvent.RegainReason.SATIATED), 1e-9);
    }

    @Test
    @DisplayName("other healing, armour without the rune and a body with no equipment heal the usual amount")
    void othersHealTheUsualAmount() {
        final LivingEntity wearer = wearing(mock(LivingEntity.class), socketed(lookup, rune));

        assertEquals(1.0, heal(wearer, EntityRegainHealthEvent.RegainReason.MAGIC));
        assertEquals(1.0, heal(wearing(mock(LivingEntity.class), plain()), EntityRegainHealthEvent.RegainReason.SATIATED));
        assertEquals(1.0, heal(mock(LivingEntity.class), EntityRegainHealthEvent.RegainReason.SATIATED));
    }

    private double heal(LivingEntity entity, EntityRegainHealthEvent.RegainReason reason) {
        final EntityRegainHealthEvent event = new EntityRegainHealthEvent(entity, 1.0, reason);
        handler.onHeal(event);
        return event.getAmount();
    }
}
