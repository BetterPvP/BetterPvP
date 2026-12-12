package me.mykindos.betterpvp.core.item.component.impl.durability;

import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

@DisplayName("Durability loss goes through ItemDamageEvent")
class DurabilityComponentHandlerTest {

    private final ItemStack sword = mock(ItemStack.class);
    private final DurabilityComponent durability = new DurabilityComponent(100);
    private final PluginManager pluginManager = mock(PluginManager.class);
    private DurabilityComponentHandler handler;
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getComponent(DurabilityComponent.class)).thenReturn(Optional.of(durability));
        final ItemFactory itemFactory = mock(ItemFactory.class);
        when(itemFactory.fromItemStack(sword)).thenReturn(Optional.of(instance));
        handler = new DurabilityComponentHandler(itemFactory);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("a listener that cancels it keeps the item's durability")
    void aListenerThatCancelsItKeepsTheItemsDurability() {
        listen(event -> event.setCancelled(true));

        handler.onItemDamage(new PlayerItemDamageEvent(mock(Player.class), sword, 5, 5));

        assertEquals(0, durability.getDamage());
    }

    @Test
    @DisplayName("a listener that changes the damage changes the wear")
    void aListenerThatChangesTheDamageChangesTheWear() {
        listen(event -> event.setDamage(1));

        handler.onItemDamage(new PlayerItemDamageEvent(mock(Player.class), sword, 5, 5));

        assertEquals(1, durability.getDamage());
    }

    private void listen(Consumer<ItemDamageEvent> reaction) {
        doAnswer(invocation -> {
            if (invocation.getArgument(0) instanceof ItemDamageEvent event) {
                reaction.accept(event);
            }
            return null;
        }).when(pluginManager).callEvent(any());
    }

}
