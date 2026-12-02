package me.mykindos.betterpvp.core.item;

import io.papermc.paper.datacomponent.DataComponentTypes;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.item.renderer.ItemNameRenderer;
import me.mykindos.betterpvp.core.item.renderer.ItemStackRenderer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The view of an item shows its rendered name and renderers, and strips its saved data and vanilla tooltips")
class ItemInstanceViewTest {

    private final ItemStackRenderer renderer = mock(ItemStackRenderer.class);
    private ItemInstance item;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        MockBukkitGaps.fillDefaultAttributeModifiers();
        final ItemNameRenderer names = mock(ItemNameRenderer.class);
        when(names.createName(any())).thenReturn(Component.text("Steel Sword"));
        final BaseItem base = mock(BaseItem.class);
        when(base.getItemNameRenderer()).thenReturn(names);
        when(base.getItemStackRenderers()).thenReturn(List.of(renderer));
        item = mock(ItemInstance.class);
        when(item.getBaseItem()).thenReturn(base);
        when(item.createItemStack()).thenAnswer(invocation -> {
            final ItemStack stack = new ItemStack(Material.IRON_SWORD);
            stack.editPersistentDataContainer(pdc -> pdc.set(new NamespacedKey("test", "secret"),
                    PersistentDataType.STRING, "hidden"));
            return stack;
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the shown stack carries the rendered name, hides vanilla details and loses its saved data")
    void theViewIsCleaned() {
        final ItemInstanceView view = new ItemInstanceView(item);

        final ItemStack shown = view.get(null);

        assertEquals(Component.text("Steel Sword"), view.getName());
        assertEquals(Component.text("Steel Sword"), shown.getData(DataComponentTypes.ITEM_NAME));
        assertTrue(shown.getData(DataComponentTypes.TOOLTIP_DISPLAY).hiddenComponents()
                .contains(DataComponentTypes.ENCHANTMENTS));
        assertTrue(shown.getItemFlags().contains(ItemFlag.HIDE_ATTRIBUTES));
        assertTrue(shown.getPersistentDataContainer().getKeys().isEmpty());
        verify(renderer).write(item, shown);
    }
}
