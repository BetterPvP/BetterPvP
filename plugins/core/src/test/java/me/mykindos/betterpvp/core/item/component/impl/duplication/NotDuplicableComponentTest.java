package me.mykindos.betterpvp.core.item.component.impl.duplication;

import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemInstanceView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Marking an item not duplicable")
class NotDuplicableComponentTest {

    @Test
    @DisplayName("an unmarked item may be duplicated, with no refusal")
    void anUnmarkedItemIsDuplicable() {
        final ItemInstance item = item(Optional.empty(), Component.text("Sword"));

        assertTrue(NotDuplicableComponent.isDuplicable(item));
        assertNull(NotDuplicableComponent.refusal(item));
    }

    @Test
    @DisplayName("a marked item is refused with a message naming it")
    void aMarkedItemIsRefused() {
        final Component name = Component.text("Crystal");
        final ItemInstance item = item(Optional.of(NotDuplicableComponent.INSTANCE), name);

        assertFalse(NotDuplicableComponent.isDuplicable(item));
        final TranslatableComponent refusal = assertInstanceOf(TranslatableComponent.class,
                NotDuplicableComponent.refusal(item));
        assertEquals("core.item.duplication.refused", refusal.key());
        assertEquals(name, refusal.arguments().getFirst().asComponent());
    }

    @Test
    @DisplayName("copying the component keeps the shared instance")
    void copyKeepsTheSharedInstance() {
        assertSame(NotDuplicableComponent.INSTANCE, NotDuplicableComponent.INSTANCE.copy());
    }

    private static ItemInstance item(Optional<NotDuplicableComponent> marker, Component name) {
        final ItemInstance item = mock(ItemInstance.class);
        when(item.getComponent(NotDuplicableComponent.class)).thenReturn(marker);
        final ItemInstanceView view = mock(ItemInstanceView.class);
        when(view.getName()).thenReturn(name);
        when(item.getView()).thenReturn(view);
        return item;
    }
}
