package me.mykindos.betterpvp.core.access.listener;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.access.AccessRequirement;
import me.mykindos.betterpvp.core.access.AccessScope;
import me.mykindos.betterpvp.core.access.ItemAccessService;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.interaction.actor.PlayerInteractionActor;
import me.mykindos.betterpvp.core.interaction.event.InteractionPreExecuteEvent;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.utilities.model.display.actionbar.ActionBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Using, hitting with or wearing an item the player hasn't unlocked is stopped, and they are told why on the action
 * bar, at most once per item every second and a half.
 */
@DisplayName("The item access listener")
class ItemAccessListenerTest {

    private static final NamespacedKey SWORD = new NamespacedKey("betterpvp", "ancient_sword");

    private final ItemAccessService access = mock(ItemAccessService.class);
    private final ItemFactory items = mock(ItemFactory.class);
    private final ItemRegistry registry = mock(ItemRegistry.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ActionBar actionBar = mock(ActionBar.class);
    private final BaseItem sword = mock(BaseItem.class);
    private final AccessRequirement locked = new AccessRequirement(Key.key("betterpvp", "level"),
            Component.text("Reach level 10"), Set.of(AccessScope.USE, AccessScope.DAMAGE, AccessScope.WEAR), false);
    private ServerMock server;
    private ItemStack swordStack;
    private PlayerMock player;
    private ItemAccessListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        swordStack = new ItemStack(Material.DIAMOND_SWORD);
        final ItemInstance instance = mock(ItemInstance.class);
        when(instance.getBaseItem()).thenReturn(sword);
        when(items.fromItemStack(any())).thenReturn(Optional.empty());
        when(items.fromItemStack(swordStack)).thenReturn(Optional.of(instance));
        when(registry.getKey(sword)).thenReturn(SWORD);
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getActionBar()).thenReturn(actionBar);
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        when(access.firstBlocker(eq(player), eq(sword), eq(Key.key("betterpvp", "ancient_sword")), any()))
                .thenReturn(Optional.of(locked));
        listener = new ItemAccessListener(clients, access, items, registry);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("using a locked item on a block, or clicking with it, is stopped")
    void use() {
        final BlockDamageEvent dig = new BlockDamageEvent(player, block(), swordStack, false);
        listener.onUse(dig);
        assertTrue(dig.isCancelled());

        player.getInventory().setItemInMainHand(swordStack);
        final PlayerInteractEvent click = new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, swordStack, null,
                BlockFace.UP, EquipmentSlot.HAND);
        listener.onInteract(click);
        assertEquals(Event.Result.DENY, click.useItemInHand());

        final InteractionPreExecuteEvent ability = mock(InteractionPreExecuteEvent.class);
        final PlayerInteractionActor actor = mock(PlayerInteractionActor.class);
        when(actor.getPlayer()).thenReturn(player);
        when(ability.getActor()).thenReturn(actor);
        listener.onInteraction(ability);
        verify(ability).setCancelled(true);
    }

    @Test
    @DisplayName("hitting with a locked item is stopped")
    void damage() {
        player.getInventory().setItemInMainHand(swordStack);
        final EntityDamageByEntityEvent hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getDamager()).thenReturn(player);

        listener.onDamage(hit);

        verify(hit).setCancelled(true);
    }

    @Test
    @DisplayName("putting on locked armour puts the old piece back")
    void wear() {
        final ItemStack old = new ItemStack(Material.LEATHER_HELMET);
        player.getInventory().setHelmet(swordStack);
        final PlayerArmorChangeEvent equip = mock(PlayerArmorChangeEvent.class);
        when(equip.getPlayer()).thenReturn(player);
        when(equip.getNewItem()).thenReturn(swordStack);
        when(equip.getOldItem()).thenReturn(old);
        when(equip.getSlotType()).thenReturn(PlayerArmorChangeEvent.SlotType.HEAD);

        try (MockedStatic<JavaPlugin> plugin = Mockito.mockStatic(JavaPlugin.class)) {
            final Core core = mock(Core.class);
            when(core.isEnabled()).thenReturn(true);
            plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
            listener.onArmorChange(equip);
        }

        assertEquals(Material.LEATHER_HELMET, player.getInventory().getHelmet().getType());
    }

    @Test
    @DisplayName("the player is told on the action bar, once per item in a short window")
    void tellsOnce() {
        listener.onUse(new BlockDamageEvent(player, block(), swordStack, false));
        listener.onUse(new BlockDamageEvent(player, block(), swordStack, false));

        verify(actionBar, times(1)).add(anyInt(), any());
    }

    @Test
    @DisplayName("allowed items, items it doesn't know, empty hands and off-hand clicks go through")
    void allowed() {
        final ItemStack plain = new ItemStack(Material.STONE_SWORD);
        final BlockDamageEvent plainDig = new BlockDamageEvent(player, block(), plain, false);
        listener.onUse(plainDig);

        final BlockDamageEvent emptyHand = new BlockDamageEvent(player, block(), new ItemStack(Material.AIR), false);
        listener.onUse(emptyHand);

        final PlayerInteractEvent offHand = new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, swordStack, null,
                BlockFace.UP, EquipmentSlot.OFF_HAND);
        listener.onInteract(offHand);

        when(access.firstBlocker(any(), any(), any(), any())).thenReturn(Optional.empty());
        final BlockDamageEvent unlocked = new BlockDamageEvent(player, block(), swordStack, false);
        listener.onUse(unlocked);

        assertFalse(plainDig.isCancelled());
        assertFalse(emptyHand.isCancelled());
        assertFalse(offHand.useItemInHand() == Event.Result.DENY);
        assertFalse(unlocked.isCancelled());
        verify(actionBar, never()).add(anyInt(), any());
    }

    private Block block() {
        return player.getWorld().getBlockAt(0, 64, 0);
    }
}
