package me.mykindos.betterpvp.core.item.overload;

import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemGroup;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.InOrder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Holding more powerful weapons than the cap slows a player, building up over time")
class OverloadListenerTest {

    private final EffectManager effects = mock(EffectManager.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ItemFactory items = mock(ItemFactory.class);
    private OverloadConfig settings = settings(true, "LEGENDARY", false, false, 0);
    private ServerMock server;
    private PlayerMock player;
    private OverloadListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        when(items.fromItemStack(any())).thenReturn(Optional.empty());
        reads(Material.DIAMOND_SWORD, ItemRarity.LEGENDARY, ItemGroup.WEAPON);
        reads(Material.IRON_SWORD, ItemRarity.COMMON, ItemGroup.WEAPON);
        reads(Material.DIAMOND_CHESTPLATE, ItemRarity.MYTHICAL, ItemGroup.ARMOR);
        reads(Material.BREAD, ItemRarity.LEGENDARY, ItemGroup.CONSUMABLE);
        // An unenabled Core runs next-tick tasks straight away
        listener = new OverloadListener(mock(Core.class), items, effects, clients, FixedConfig.from(() -> settings));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("on joining, a player over the cap is overloaded straight away by how far over they are")
    void joiningSnapsToTheTarget() {
        hotbar(Material.DIAMOND_SWORD, Material.DIAMOND_SWORD, Material.DIAMOND_SWORD, Material.IRON_SWORD);

        listener.onJoin(new PlayerJoinEvent(player, (String) null));
        listener.onUpdate();

        verify(effects).addEffect(player, null, EffectTypes.OVERLOADED, "Overload", 2, -1, true, true, false, null);
        verify(clients.search().online(player).getGamer().getActionBar()).add(eq(150), any());
    }

    @Test
    @DisplayName("picking up more raises the level one step per rise time, and dropping them clears it at once")
    void theLevelRisesOverTimeAndFallsAtOnce() {
        hotbar(Material.DIAMOND_SWORD);
        listener.onUpdate();

        hotbar(Material.DIAMOND_SWORD, Material.DIAMOND_SWORD, Material.DIAMOND_SWORD);
        listener.onSlotChange(slotChanged());
        for (int tick = 0; tick < 25; tick++) {
            listener.onUpdate();
        }

        final InOrder order = inOrder(effects);
        order.verify(effects).addEffect(player, null, EffectTypes.OVERLOADED, "Overload", 1, -1, true, true, false, null);
        order.verify(effects).addEffect(player, null, EffectTypes.OVERLOADED, "Overload", 2, -1, true, true, false, null);

        hotbar(Material.DIAMOND_SWORD);
        listener.onSlotChange(slotChanged());
        listener.onUpdate();
        verify(effects).removeEffect(player, EffectTypes.OVERLOADED, "Overload", false);
    }

    @Test
    @DisplayName("common weapons and powerful non-weapons don't count, nor armour unless armour is counted")
    void onlyPowerfulWeaponsCount() {
        hotbar(Material.DIAMOND_SWORD, Material.IRON_SWORD, Material.IRON_SWORD, Material.BREAD, Material.BREAD);
        player.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        listener.onUpdate();
        verify(effects, never()).addEffect(any(), any(), any(), any(), anyInt(), anyLong(), eq(true), eq(true), eq(false),
                any());

        settings = settings(true, "not a rarity", true, false, 0);
        listener.onQuit(new PlayerQuitEvent(player, (String) null));
        listener.onUpdate();
        verify(effects).addEffect(player, null, EffectTypes.OVERLOADED, "Overload", 1, -1, true, true, false, null);
    }

    @Test
    @DisplayName("turning overload off clears it, and leaving takes it off")
    void turningItOffClearsIt() {
        hotbar(Material.DIAMOND_SWORD, Material.DIAMOND_SWORD);
        listener.onUpdate();
        verify(effects).addEffect(player, null, EffectTypes.OVERLOADED, "Overload", 1, -1, true, true, false, null);

        settings = settings(false, "LEGENDARY", false, false, 0);
        listener.onUpdate();
        verify(effects).removeEffect(player, EffectTypes.OVERLOADED, "Overload", false);
        verify(clients.search().online(player).getGamer().getActionBar()).remove(any());

        listener.onQuit(new PlayerQuitEvent(player, (String) null));
        verify(effects, times(2)).removeEffect(player, EffectTypes.OVERLOADED, "Overload", false);
    }

    @Test
    @DisplayName("at the cap, a powerful weapon picked up goes to the backpack instead of the hotbar")
    void pickupsGoToTheBackpackAtTheCap() {
        hotbar(Material.DIAMOND_SWORD);

        final EntityPickupItemEvent atCap = pickup(Material.DIAMOND_SWORD);
        assertTrue(atCap.isCancelled());
        assertEquals(Material.DIAMOND_SWORD, player.getInventory().getItem(9).getType());

        assertFalse(pickup(Material.IRON_SWORD).isCancelled());

        settings = settings(true, "LEGENDARY", false, true, 0);
        assertFalse(pickup(Material.DIAMOND_SWORD).isCancelled());
    }

    @Test
    @DisplayName("below the cap, pickups land wherever vanilla puts them")
    void pickupsBelowTheCapAreLeftAlone() {
        settings = settings(true, "LEGENDARY", false, false, 0);
        hotbar(Material.IRON_SWORD);

        assertFalse(pickup(Material.DIAMOND_SWORD).isCancelled());
    }

    private PlayerInventorySlotChangeEvent slotChanged() {
        final PlayerInventorySlotChangeEvent event = mock(PlayerInventorySlotChangeEvent.class);
        when(event.getPlayer()).thenReturn(player);
        return event;
    }

    private EntityPickupItemEvent pickup(Material material) {
        final Item drop = player.getWorld().dropItem(player.getLocation(), new ItemStack(material));
        final EntityPickupItemEvent event = new EntityPickupItemEvent(player, drop, 0);
        listener.onPickup(event);
        return event;
    }

    private void hotbar(Material... materials) {
        player.getInventory().clear();
        for (int slot = 0; slot < materials.length; slot++) {
            player.getInventory().setItem(slot, new ItemStack(materials[slot]));
        }
    }

    private void reads(Material material, ItemRarity rarity, ItemGroup group) {
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getRarity()).thenReturn(rarity);
        when(instance.getItemGroup()).thenReturn(group);
        when(items.fromItemStack(argThat(stack -> stack != null
                && stack.getType() == material))).thenReturn(Optional.of(instance));
    }

    private static OverloadConfig settings(boolean enabled, String threshold, boolean countArmor, boolean countInventory,
                                           double fallSeconds) {
        return new OverloadConfig(enabled, 1, 0.1, 6, 1.0, fallSeconds, threshold, countArmor, countInventory, true,
                true);
    }
}
