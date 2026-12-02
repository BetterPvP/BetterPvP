package me.mykindos.betterpvp.core.playerstate;

import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A player's state goes to the network as JSON and comes back the same: items by their item key with every piece of
 * their persistent data, effects, stats and where they stood.
 */
@DisplayName("The player state codec")
class PlayerStateCodecTest {

    private static final NamespacedKey SWORD = new NamespacedKey("betterpvp", "standard_sword");

    private final ItemFactory items = mock(ItemFactory.class, RETURNS_DEEP_STUBS);
    private PlayerStateCodec codec;
    private ItemDataCodec itemCodec;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        // Custom items come from the registry, vanilla ones from their fallback item
        final BaseItem sword = mock(BaseItem.class);
        when(sword.getModel()).thenAnswer(invocation -> customModel());
        when(items.getItemRegistry().getItem(any(NamespacedKey.class))).thenReturn(null);
        when(items.getItemRegistry().getItem(SWORD)).thenReturn(sword);
        when(items.getFallbackItem(any(Material.class))).thenAnswer(invocation -> {
            final BaseItem fallback = mock(BaseItem.class);
            when(fallback.getModel()).thenReturn(new ItemStack(invocation.<Material>getArgument(0)));
            return fallback;
        });
        itemCodec = new ItemDataCodec(items);
        codec = new PlayerStateCodec(itemCodec);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a whole player state comes back as it went out")
    void roundTrip() {
        final UUID id = UUID.randomUUID();
        final PlayerState state = PlayerState.builder()
                .playerId(id)
                .version(7)
                .inventory(Map.of(0, new ItemStack(Material.DIRT, 32), 39, new ItemStack(Material.IRON_HELMET)))
                .enderChest(Map.of(5, new ItemStack(Material.DIAMOND, 3)))
                .effects(List.of(new StoredEffect("Speed", "Sprint", 2, 4_000L, false, true)))
                .health(13.5)
                .foodLevel(17)
                .saturation(2.5f)
                .exhaustion(0.75f)
                .level(12)
                .exp(0.4f)
                .gameMode(GameMode.ADVENTURE)
                .heldSlot(4)
                .position(new StoredPosition("spawn", 10.5, 64, -3.25, 90f, -10f))
                .build();

        final PlayerState back = codec.decode(id, 8, codec.encode(state));

        assertEquals(id, back.getPlayerId());
        assertEquals(8, back.getVersion());
        assertEquals(Material.DIRT, back.getInventory().get(0).getType());
        assertEquals(32, back.getInventory().get(0).getAmount());
        assertEquals(Material.IRON_HELMET, back.getInventory().get(39).getType());
        assertEquals(3, back.getEnderChest().get(5).getAmount());
        assertEquals(state.getEffects(), back.getEffects());
        assertEquals(13.5, back.getHealth());
        assertEquals(17, back.getFoodLevel());
        assertEquals(2.5f, back.getSaturation());
        assertEquals(0.75f, back.getExhaustion());
        assertEquals(12, back.getLevel());
        assertEquals(0.4f, back.getExp());
        assertEquals(GameMode.ADVENTURE, back.getGameMode());
        assertEquals(4, back.getHeldSlot());
        assertEquals(state.getPosition(), back.getPosition());
    }

    @Test
    @DisplayName("a state without a position comes back without one, and empty slots aren't kept")
    void noPosition() {
        final PlayerState state = PlayerState.builder()
                .playerId(UUID.randomUUID())
                .inventory(Map.of(1, new ItemStack(Material.AIR)))
                .enderChest(Map.of())
                .effects(List.of())
                .gameMode(GameMode.SURVIVAL)
                .build();

        final PlayerState back = codec.decode(state.getPlayerId(), 1, codec.encode(state));

        assertNull(back.getPosition());
        assertTrue(back.getInventory().isEmpty());
    }

    @Test
    @DisplayName("a custom item is rebuilt from its item key with all of its persistent data")
    void customItemData() {
        final ItemStack sword = customModel();
        final NamespacedKey owner = new NamespacedKey("betterpvp", "owner");
        final NamespacedKey nested = new NamespacedKey("betterpvp", "stats");
        sword.editPersistentDataContainer(data -> {
            data.set(owner, PersistentDataType.STRING, "Steve");
            data.set(new NamespacedKey("betterpvp", "b"), PersistentDataType.BYTE, (byte) 3);
            data.set(new NamespacedKey("betterpvp", "s"), PersistentDataType.SHORT, (short) 4);
            data.set(new NamespacedKey("betterpvp", "i"), PersistentDataType.INTEGER, 5);
            data.set(new NamespacedKey("betterpvp", "l"), PersistentDataType.LONG, 6L);
            data.set(new NamespacedKey("betterpvp", "f"), PersistentDataType.FLOAT, 7.5f);
            data.set(new NamespacedKey("betterpvp", "d"), PersistentDataType.DOUBLE, 8.25);
            data.set(new NamespacedKey("betterpvp", "bytes"), PersistentDataType.BYTE_ARRAY, new byte[]{1, 2, 3});
            data.set(new NamespacedKey("betterpvp", "ints"), PersistentDataType.INTEGER_ARRAY, new int[]{9, 10});
            data.set(new NamespacedKey("betterpvp", "longs"), PersistentDataType.LONG_ARRAY, new long[]{11L, 12L});
            data.set(new NamespacedKey("betterpvp", "names"), PersistentDataType.LIST.strings(), List.of("a", "b"));
            final PersistentDataContainer child = data.getAdapterContext().newPersistentDataContainer();
            child.set(new NamespacedKey("betterpvp", "kills"), PersistentDataType.INTEGER, 42);
            data.set(nested, PersistentDataType.TAG_CONTAINER, child);
        });

        final ItemStack back = itemCodec.decode(itemCodec.encode(sword));

        final var data = back.getPersistentDataContainer();
        assertEquals("betterpvp:standard_sword", data.get(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING));
        assertEquals("Steve", data.get(owner, PersistentDataType.STRING));
        assertEquals((byte) 3, data.get(new NamespacedKey("betterpvp", "b"), PersistentDataType.BYTE));
        assertEquals((short) 4, data.get(new NamespacedKey("betterpvp", "s"), PersistentDataType.SHORT));
        assertEquals(5, data.get(new NamespacedKey("betterpvp", "i"), PersistentDataType.INTEGER));
        assertEquals(6L, data.get(new NamespacedKey("betterpvp", "l"), PersistentDataType.LONG));
        assertEquals(7.5f, data.get(new NamespacedKey("betterpvp", "f"), PersistentDataType.FLOAT));
        assertEquals(8.25, data.get(new NamespacedKey("betterpvp", "d"), PersistentDataType.DOUBLE));
        assertArrayEquals(new byte[]{1, 2, 3}, data.get(new NamespacedKey("betterpvp", "bytes"), PersistentDataType.BYTE_ARRAY));
        assertArrayEquals(new int[]{9, 10}, data.get(new NamespacedKey("betterpvp", "ints"), PersistentDataType.INTEGER_ARRAY));
        assertArrayEquals(new long[]{11L, 12L}, data.get(new NamespacedKey("betterpvp", "longs"), PersistentDataType.LONG_ARRAY));
        assertEquals(List.of("a", "b"), data.get(new NamespacedKey("betterpvp", "names"), PersistentDataType.LIST.strings()));
        assertEquals(42, data.get(nested, PersistentDataType.TAG_CONTAINER)
                .get(new NamespacedKey("betterpvp", "kills"), PersistentDataType.INTEGER));
    }

    @Test
    @DisplayName("data the model carries but the saved item didn't is cleared")
    void staleModelDataIsCleared() {
        final ItemStack saved = customModel();
        saved.editPersistentDataContainer(data -> data.remove(new NamespacedKey("betterpvp", "fresh")));

        final ItemStack back = itemCodec.decode(itemCodec.encode(saved));

        assertTrue(!back.getPersistentDataContainer().has(new NamespacedKey("betterpvp", "fresh")));
    }

    @Test
    @DisplayName("an empty slot encodes to nothing, and an item whose key no longer resolves is dropped")
    void emptyAndUnknown() {
        assertNull(itemCodec.encode(null));
        assertNull(itemCodec.encode(new ItemStack(Material.AIR)));

        final var unknown = itemCodec.encode(new ItemStack(Material.STONE));
        unknown.addProperty("item", "betterpvp:removed_item");
        assertNull(itemCodec.decode(unknown));

        final var notAnItem = itemCodec.encode(new ItemStack(Material.STONE));
        notAnItem.addProperty("item", "minecraft:water");
        assertNull(itemCodec.decode(notAnItem));
    }

    /** A custom sword's model, carrying its item key and a piece of data only the model sets. */
    private static ItemStack customModel() {
        final ItemStack model = new ItemStack(Material.IRON_SWORD);
        model.editPersistentDataContainer(data -> {
            data.set(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING, SWORD.toString());
            data.set(new NamespacedKey("betterpvp", "fresh"), PersistentDataType.BYTE, (byte) 1);
        });
        return model;
    }
}
