package me.mykindos.betterpvp.core.item.component.impl.uuid;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The duplicate scan")
class DuplicateScanTest {

    private final UUID legendary = UUID.randomUUID();
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ClientManager clientManager = mock(ClientManager.class);
    private final Player player = mock(Player.class);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void setUp() {
        final ItemRegistry registry = mock(ItemRegistry.class);
        when(registry.getKey(any(BaseItem.class))).thenReturn(new NamespacedKey("core", "legendary"));
        when(itemFactory.getItemRegistry()).thenReturn(registry);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn((List) List.of(player));
        when(player.getName()).thenReturn("Duper");
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        final Inventory enderChest = inventory();
        when(player.getEnderChest()).thenReturn(enderChest);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("reports two copies of one item in the same inventory")
    void reportsTwoCopiesOfOneItemInTheSameInventory() {
        final List<ItemStack> copies = List.of(copy(), copy());
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.iterator()).thenAnswer(invocation -> copies.listIterator());
        when(player.getInventory()).thenReturn(inventory);

        new UUIDController(itemFactory, clientManager).checkPlayers();

        verify(clientManager, times(1)).sendMessageToRank(eq("Core"), any(), eq(Rank.TRIAL_MOD));
    }

    @Test
    @DisplayName("reports a copy in the ender chest and one carried")
    void reportsACopyInTheEnderChestAndOneCarried() {
        final List<ItemStack> carried = List.of(copy());
        final List<ItemStack> stored = List.of(copy());
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.iterator()).thenAnswer(invocation -> carried.listIterator());
        final Inventory enderChest = mock(Inventory.class);
        when(enderChest.iterator()).thenAnswer(invocation -> stored.listIterator());
        when(player.getInventory()).thenReturn(inventory);
        when(player.getEnderChest()).thenReturn(enderChest);

        new UUIDController(itemFactory, clientManager).checkPlayers();

        verify(clientManager, times(1)).sendMessageToRank(eq("Core"), any(), eq(Rank.TRIAL_MOD));
    }

    private ItemStack copy() {
        final ItemStack stack = mock(ItemStack.class);
        when(stack.getType()).thenReturn(Material.DIAMOND_SWORD);
        final UUIDProperty property = new UUIDProperty(legendary);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getBaseItem()).thenReturn(mock(BaseItem.class));
        when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.of(property));
        when(itemFactory.fromItemStack(stack)).thenReturn(Optional.of(instance));
        return stack;
    }

    private static Inventory inventory() {
        final Inventory inventory = mock(Inventory.class);
        when(inventory.iterator()).thenAnswer(invocation -> List.<ItemStack>of().listIterator());
        return inventory;
    }

}
