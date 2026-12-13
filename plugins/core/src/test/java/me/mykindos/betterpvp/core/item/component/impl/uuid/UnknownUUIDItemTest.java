package me.mykindos.betterpvp.core.item.component.impl.uuid;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A UUID item minted on another server")
class UnknownUUIDItemTest {

    private final UUID legendary = UUID.randomUUID();
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final UUIDRepository repository = mock(UUIDRepository.class);
    private final UUIDManager uuidManager = new UUIDManager(repository);
    private final ItemStack stack = mock(ItemStack.class);
    private UUIDController controller;

    @BeforeEach
    void setUp() {
        final BaseItem baseItem = mock(BaseItem.class);
        final ItemRegistry itemRegistry = mock(ItemRegistry.class);
        when(itemRegistry.getKey(baseItem)).thenReturn(new NamespacedKey("champions", "legendary"));
        when(itemFactory.getItemRegistry()).thenReturn(itemRegistry);

        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getBaseItem()).thenReturn(baseItem);
        when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.of(new UUIDProperty(legendary)));
        when(stack.getType()).thenReturn(Material.DIAMOND_SWORD);
        when(itemFactory.fromItemStack(stack)).thenReturn(Optional.of(instance));

        controller = new UUIDController(itemFactory, mock(ClientManager.class), uuidManager);
    }

    @Test
    @DisplayName("is recognised from the item itself and recorded on this server")
    void isRecognisedFromTheItemItself() {
        final Optional<UUIDItem> uuidItem = controller.getUUIDItem(stack);

        assertTrue(uuidItem.isPresent(), "The item was not recognised");
        assertEquals("champions:legendary", uuidItem.get().getIdentifier());
        assertTrue(uuidManager.getObject(legendary.toString()).isPresent(), "The item was not recorded");
        verify(repository).save(any());
    }

    @Test
    @DisplayName("cannot be cloned")
    void cannotBeCloned() {
        final InventoryClickEvent event = mock(InventoryClickEvent.class);
        final Player player = mock(Player.class);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getAction()).thenReturn(InventoryAction.CLONE_STACK);
        when(event.getCurrentItem()).thenReturn(stack);

        new UuidInventoryListener(mock(Core.class), itemFactory, controller, new UuidItemTrail(controller, itemFactory))
                .onItemClone(event);

        verify(event).setCancelled(true);
    }

}
