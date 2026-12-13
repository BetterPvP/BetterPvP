package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.unbreaking;

import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.lookup;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.plain;
import static me.mykindos.betterpvp.core.item.component.impl.socketables.RuneFixtures.socketed;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("An unbreaking item never loses durability")
class UnbreakingRuneHandlerTest {

    private final UnbreakingRune rune = new UnbreakingRune();
    private final ComponentLookupService lookup = lookup();
    private final UnbreakingRuneHandler handler = new UnbreakingRuneHandler(rune, lookup);

    @Test
    @DisplayName("damage to an item with the rune is cancelled, and other items wear as usual")
    void onlyTheRuneStopsWear() {
        final PlayerItemDamageEvent unbreaking = wear(socketed(lookup, rune));
        final PlayerItemDamageEvent ordinary = wear(plain());

        verify(unbreaking).setCancelled(true);
        verify(ordinary, never()).setCancelled(anyBoolean());
    }

    private PlayerItemDamageEvent wear(ItemStack item) {
        final PlayerItemDamageEvent event = mock(PlayerItemDamageEvent.class);
        when(event.getItem()).thenReturn(item);
        handler.onPreDurability(event);
        return event;
    }
}
