package me.mykindos.betterpvp.core.combat.click;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEndEvent;
import me.mykindos.betterpvp.core.combat.click.events.RightClickEvent;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.utilities.UtilItem;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Holding right click: a click starts a hold that each tick renews while the same item is held, and it ends when the
 * player lets go, switches item, left clicks a sword or stops using a blocking item. The cosmetic shield a block puts in
 * the off hand can't be picked up, clicked, dropped or kept after the hold.
 */
class RightClickListenerTest {

    private ServerMock server;
    private RightClickListener listener;
    private PlayerMock player;
    private Gamer gamer;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final ClientManager clients = mock(ClientManager.class);
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        listener = new ConstructorGraph(Map.of(ClientManager.class, clients)).get(RightClickListener.class);

        player = server.addPlayer("Steve");
        gamer = mock(Gamer.class);
        when(gamer.getPlayer()).thenReturn(player);
        final Client client = mock(Client.class);
        when(client.getGamer()).thenReturn(gamer);
        when(search.online(player)).thenReturn(client);
        player.getInventory().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A right click starts a hold, a second one marks it as held, and each tick renews it while the item stays")
    void aClickStartsAndRenewsAHold() {
        listener.onRightClick(rightClick());
        listener.onRightClick(rightClick());
        listener.onUpdate();

        final List<RightClickEvent> clicks = fired(RightClickEvent.class);
        assertEquals(3, clicks.size());
        assertFalse(clicks.get(0).isHoldClick());
        assertTrue(clicks.get(1).isHoldClick());
        assertTrue(clicks.get(2).isHoldClick(), "the tick re-sends the hold");
        verify(gamer, atLeastOnce()).setLastBlock(anyLong());
        assertTrue(fired(RightClickEndEvent.class).isEmpty());
    }

    @Test
    @DisplayName("A hold ends a quarter second after the last click, or at once when the item in hand changes")
    void aHoldEnds() throws InterruptedException {
        listener.onRightClick(rightClick());
        Thread.sleep(260);
        listener.onUpdate();
        assertEquals(1, fired(RightClickEndEvent.class).size());
        verify(gamer).setLastBlock(-1);

        listener.onRightClick(rightClick());
        player.getInventory().setItemInMainHand(new ItemStack(Material.BOW));
        listener.onUpdate();
        assertEquals(2, fired(RightClickEndEvent.class).size());
    }

    @Test
    @DisplayName("A player who can block ends the hold as soon as they stop using the item, if they hold no cosmetic shield")
    void blockersEndWhenTheyLetGo() {
        when(gamer.canBlock()).thenReturn(true);
        listener.onRightClick(rightClick());

        listener.onUpdate();

        assertEquals(1, fired(RightClickEndEvent.class).size());
    }

    @Test
    @DisplayName("With a cosmetic shield up, a blocker gets a short grace before the hold ends")
    void aCosmeticShieldGetsAGracePeriod() throws InterruptedException {
        when(gamer.canBlock()).thenReturn(true);
        listener.onRightClick(rightClick());
        player.getInventory().setItemInOffHand(UtilItem.makeUndroppable(new ItemStack(Material.SHIELD)));

        listener.onUpdate();
        assertTrue(fired(RightClickEndEvent.class).isEmpty(), "inside the grace");
        Thread.sleep(170);
        listener.onUpdate();

        assertEquals(1, fired(RightClickEndEvent.class).size());
    }

    @Test
    @DisplayName("Left clicking a sword during a hold ends it and takes the cosmetic shield away")
    void aLeftClickEndsTheHold() {
        listener.onRightClick(rightClick());
        player.getInventory().setItemInOffHand(UtilItem.makeUndroppable(new ItemStack(Material.SHIELD)));

        listener.onRightClick(new PlayerInteractEvent(player, Action.LEFT_CLICK_AIR, player.getInventory().getItemInMainHand(),
                null, BlockFace.SELF, EquipmentSlot.HAND));

        verify(gamer).setLastBlock(-1);
        assertEquals(Material.AIR, player.getInventory().getItemInOffHand().getType());
        listener.onUpdate();
        assertEquals(1, fired(RightClickEvent.class).size(), "nothing left to renew");
    }

    @Test
    @DisplayName("Off-hand clicks and physical presses start no hold")
    void otherInteractionsAreIgnored() {
        listener.onRightClick(new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, null, null, BlockFace.SELF, EquipmentSlot.OFF_HAND));
        listener.onRightClick(new PlayerInteractEvent(player, Action.PHYSICAL, null, null, BlockFace.SELF, EquipmentSlot.HAND));

        assertTrue(fired(RightClickEvent.class).isEmpty());
    }

    @Test
    @DisplayName("A left click straight after a drop is cancelled, since dropping an item fires one")
    void aDropDoesNotCountAsAClick() {
        listener.onDrop(new PlayerDropItemEvent(player, drop(new ItemStack(Material.DIRT))));
        final PlayerInteractEvent click = new PlayerInteractEvent(player, Action.LEFT_CLICK_AIR, null, null, BlockFace.SELF, EquipmentSlot.HAND);

        listener.onInteract(click);

        assertTrue(click.isCancelled());
    }

    @Test
    @DisplayName("Ordinary items in the off hand go back to the inventory each tick, and a cosmetic shield stays")
    void theOffHandIsEmptied() {
        player.getInventory().setItemInOffHand(new ItemStack(Material.TORCH, 4));

        listener.onUpdate();

        assertEquals(Material.AIR, player.getInventory().getItemInOffHand().getType());
        assertTrue(player.getInventory().contains(Material.TORCH, 4));

        player.getInventory().setItemInOffHand(UtilItem.makeUndroppable(new ItemStack(Material.SHIELD)));
        listener.onUpdate();
        assertEquals(Material.SHIELD, player.getInventory().getItemInOffHand().getType());
    }

    @Test
    @DisplayName("A cosmetic shield can't be picked up, clicked or dropped, and goes when the hold ends or nothing blocks")
    void theCosmeticShieldStaysPut() {
        final ItemStack shield = UtilItem.makeUndroppable(new ItemStack(Material.SHIELD));

        final Item dropped = drop(shield);
        final EntityPickupItemEvent pickup = new EntityPickupItemEvent(player, dropped, 0);
        listener.onPickupShield(pickup);
        assertTrue(pickup.isCancelled());

        final InventoryClickEvent click = new InventoryClickEvent(player.openInventory(player.getInventory()),
                InventoryType.SlotType.QUICKBAR, 40, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        click.setCurrentItem(shield);
        listener.onClickOffhand(click);
        assertTrue(click.isCancelled());

        final PlayerDropItemEvent drop = new PlayerDropItemEvent(player, drop(shield));
        listener.onDropOffhand(drop);
        assertTrue(drop.isCancelled());

        player.getInventory().setItemInOffHand(shield);
        listener.onReleaseClick(new RightClickEndEvent(player));
        assertEquals(Material.AIR, player.getInventory().getItemInOffHand().getType());

        player.getInventory().setItemInOffHand(shield);
        listener.onFinalShieldCheck(new RightClickEvent(player, null, false, EquipmentSlot.HAND));
        assertEquals(Material.AIR, player.getInventory().getItemInOffHand().getType(), "nothing is blocking");
    }

    private PlayerInteractEvent rightClick() {
        return new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, player.getInventory().getItemInMainHand(), null,
                BlockFace.SELF, EquipmentSlot.HAND);
    }

    private Item drop(ItemStack stack) {
        return player.getWorld().dropItem(player.getLocation(), stack);
    }

    private <T> List<T> fired(Class<T> type) {
        return server.getPluginManager().getFiredEvents().filter(type::isInstance).map(type::cast).toList();
    }
}
