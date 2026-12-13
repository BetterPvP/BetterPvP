package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.moonseer;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectType;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.wearing;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@DisplayName("Moonseer armour gives night vision and keeps blindness and darkness away")
class MoonseerRuneHandlerTest {

    private final ComponentLookupService lookup = lookup();
    private final EffectManager effects = mock(EffectManager.class);
    private MoonseerRune rune;
    private MoonseerRuneHandler handler;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        rune = new MoonseerRune(() -> null);
        handler = new MoonseerRuneHandler(effects, rune, lookup);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("putting the armour on grants lasting night vision, and taking it off removes it")
    void armourGrantsNightVision() {
        final LivingEntity wearer = wearing(mock(LivingEntity.class), plain(), socketed(lookup, rune));
        handler.onEquip(changed(wearer));
        verify(effects).addEffect(wearer, null, EffectTypes.NIGHT_VISION, "Moonseer", 1, Long.MAX_VALUE, true, true,
                false, null);

        final LivingEntity undressed = wearing(mock(LivingEntity.class), plain());
        handler.onEquip(changed(undressed));
        verify(effects).removeEffect(undressed, EffectTypes.NIGHT_VISION, "Moonseer");

        handler.onEquip(changed(mock(LivingEntity.class)));
        verifyNoMoreInteractions(effects);
    }

    @Test
    @DisplayName("blindness and darkness are refused while the armour is worn, other effects are not")
    void blindnessIsRefused() {
        final LivingEntity wearer = wearing(mock(LivingEntity.class), plain(), socketed(lookup, rune));

        assertTrue(receive(wearer, EffectTypes.BLINDNESS).isCancelled());
        assertTrue(receive(wearer, EffectTypes.DARKNESS).isCancelled());
        assertFalse(receive(wearer, EffectTypes.SPEED).isCancelled());
        assertFalse(receive(wearing(mock(LivingEntity.class), plain()), EffectTypes.BLINDNESS).isCancelled());
        assertFalse(receive(mock(LivingEntity.class), EffectTypes.BLINDNESS).isCancelled());
    }

    private EffectReceiveEvent receive(LivingEntity target, EffectType type) {
        final Effect effect = mock(Effect.class);
        when(effect.getEffectType()).thenReturn(type);
        final EffectReceiveEvent event = new EffectReceiveEvent(target, effect);
        handler.onBlindOrDarkness(event);
        return event;
    }

    private static EntityEquipmentChangedEvent changed(LivingEntity entity) {
        final EntityEquipmentChangedEvent event = mock(EntityEquipmentChangedEvent.class);
        when(event.getEntity()).thenReturn(entity);
        return event;
    }
}
