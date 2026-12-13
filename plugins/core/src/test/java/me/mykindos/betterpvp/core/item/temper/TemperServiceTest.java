package me.mykindos.betterpvp.core.item.temper;

import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.temper.TemperComponent;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.utilities.model.display.DisplayObject;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Temper is spent while an ability runs and comes back while it rests")
class TemperServiceTest {

    private static final double EPSILON = 1e-9;

    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final TemperService service = new TemperService(itemFactory, clients);
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getInventory()).thenReturn(inventory);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(player));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("an item without temper is never gated and always reads full")
    void anUntemperedItemIsNeverGated() {
        final ItemInstance sword = mock(ItemInstance.class);
        when(sword.getComponent(TemperComponent.class)).thenReturn(Optional.empty());

        assertTrue(service.drain(player, sword, 1));
        assertTrue(service.spend(player, sword, 1));
        service.restore(player, sword);
        assertEquals(1d, service.getTemper(player, sword));
        assertFalse(service.isSpent(null, sword));
        assertTrue(service.canActivate(player, sword));
    }

    @Test
    @DisplayName("a drain step is charged by elapsed time, capped at a quarter second and scaled")
    void aDrainStepIsCappedAndScaled() {
        final TemperComponent temper = new TemperComponent(new TemperProfile(4, 10, 2));
        final ItemInstance blade = tempered(temper, "core:blade");

        assertTrue(service.drain(player, blade, 2));

        // 1/4 of the bar per second, for at most 0.25 s, doubled.
        assertEquals(0.875, service.getTemper(player, blade), EPSILON);
        assertEquals(0.875, temper.getTemper(), EPSILON);
    }

    @Test
    @DisplayName("spending takes a fixed share until nothing is left, and then refuses")
    void spendingRefusesWhenSpent() {
        final TemperComponent temper = new TemperComponent(new TemperProfile(4, 10, 2));
        final ItemInstance blade = tempered(temper, "core:blade");

        assertTrue(service.spend(player, blade, 0.6));
        assertTrue(service.spend(player, blade, 0.6));
        assertTrue(service.isSpent(player, blade));
        assertFalse(service.spend(player, blade, 0.1));
        assertFalse(service.drain(player, blade, 1));
        assertFalse(service.canActivate(player, blade));

        service.restore(player, blade);
        assertEquals(1d, service.getTemper(player, blade));
    }

    @Test
    @DisplayName("an ability that needs a full bar can't start on a partly spent one")
    void aFullBarAbilityNeedsAFullBar() {
        final ItemInstance hammer = tempered(new TemperComponent(new TemperProfile(4, 10, 2).requiringFullBar()),
                "core:hammer");

        assertTrue(service.canActivate(player, hammer));
        service.spend(player, hammer, 0.01);
        assertFalse(service.canActivate(player, hammer));
    }

    @Test
    @DisplayName("a stowed bar refills on the clock after its delay")
    void aStowedBarRefillsAfterItsDelay() {
        final TemperComponent temper = new TemperComponent(new TemperProfile(4, 10, 2));
        final long now = System.currentTimeMillis();
        temper.drain(0.5, now);

        assertEquals(0.5, temper.temperAt(now + 1_000), EPSILON);
        assertEquals(0.6, temper.temperAt(now + 3_000), EPSILON);
        assertEquals(1, temper.temperAt(now + 60_000), EPSILON);
        assertEquals(0.5, temper.copy().temperAt(now + 1_000), EPSILON);
    }

    @Test
    @DisplayName("a conditional bar only refills on the tick, after its delay, while its condition holds")
    void aConditionalBarRefillsOnTheTick() {
        final boolean[] grounded = {false};
        final TemperProfile profile = new TemperProfile(4, 1, 0);
        profile.setRecoveryCondition(entity -> grounded[0]);
        final TemperComponent temper = new TemperComponent(profile);
        final ItemInstance glider = held(tempered(temper, "core:glider"), "core:glider");
        service.spend(player, glider, 0.5);
        temper.setLastDrainTime(0);

        service.tick();
        assertEquals(0.5, temper.getTemper(), EPSILON);

        sleep(50);
        service.tick();
        assertEquals(0.5, temper.getTemper(), EPSILON);

        grounded[0] = true;
        sleep(50);
        service.tick();
        assertTrue(temper.getTemper() > 0.5, "recovered to " + temper.getTemper());
    }

    @Test
    @DisplayName("the tick picks up a tempered item in hand, and rules out an ordinary one only once")
    void theTickPicksUpHeldItems() {
        final ItemInstance stick = mock(ItemInstance.class);
        when(stick.getComponent(TemperComponent.class)).thenReturn(Optional.empty());
        final ItemStack stickStack = stack("core:stick");
        when(inventory.getItemInMainHand()).thenReturn(stickStack);
        when(itemFactory.fromItemStack(stickStack)).thenReturn(Optional.of(stick));

        service.tick();
        service.tick();
        verify(itemFactory, times(1)).fromItemStack(stickStack);

        final TemperComponent temper = new TemperComponent(new TemperProfile(4, 10, 2));
        held(tempered(temper, "core:blade"), "core:blade");
        service.tick();
        assertNotNull(actionBar().getProvider().apply(gamer()));

        when(inventory.getItemInMainHand()).thenReturn(null);
        service.tick();
        assertNull(actionBar().getProvider().apply(gamer()));
    }

    @Test
    @DisplayName("the bar goes on the action bar once, and draws nothing without a wielder")
    void theBarIsAddedOnce() {
        when(inventory.getItemInMainHand()).thenReturn(null);

        service.tick();
        service.tick();

        verify(clients.search().online(player).getGamer().getActionBar(), times(1)).add(eq(900), any());
        final Gamer nobody = mock(Gamer.class);
        assertNull(actionBar().getProvider().apply(nobody));
    }

    @Test
    @DisplayName("a spent value is written to the stack when the player switches, opens, drops, dies or quits")
    void spentValuesAreWrittenAtSafeMoments() {
        final ItemInstance blade = tempered(new TemperComponent(new TemperProfile(4, 10, 2)), "core:blade");

        service.spend(player, blade, 0.1);
        service.onItemHeld(event(PlayerItemHeldEvent.class));
        service.onItemHeld(event(PlayerItemHeldEvent.class));
        verify(blade, times(1)).serializeAllComponentsToItemStack();

        service.spend(player, blade, 0.1);
        service.onInventoryOpen(opening());
        service.spend(player, blade, 0.1);
        service.onInventoryClose(closing());
        service.spend(player, blade, 0.1);
        service.onDropItem(event(PlayerDropItemEvent.class));
        service.spend(player, blade, 0.1);
        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(player);
        service.onDeath(death);
        service.spend(player, blade, 0.1);
        service.onQuit(event(PlayerQuitEvent.class));

        verify(blade, times(6)).serializeAllComponentsToItemStack();
    }

    @Test
    @DisplayName("switching to another tempered item writes the first, but the same item under a new instance is kept")
    void anotherItemWritesTheFirst() {
        final UUID id = UUID.randomUUID();
        final TemperComponent temper = new TemperComponent(new TemperProfile(4, 10, 2));
        final ItemInstance blade = tempered(temper, "core:blade");
        when(blade.getComponent(UUIDProperty.class)).thenReturn(Optional.of(new UUIDProperty(id)));
        final ItemInstance sameBlade = tempered(new TemperComponent(new TemperProfile(4, 10, 2)), "core:blade");
        when(sameBlade.getComponent(UUIDProperty.class)).thenReturn(Optional.of(new UUIDProperty(id)));

        service.spend(player, blade, 0.5);
        assertEquals(0.5, service.getTemper(player, sameBlade), EPSILON);
        verify(blade, never()).serializeAllComponentsToItemStack();

        final ItemInstance axe = tempered(new TemperComponent(new TemperProfile(4, 10, 2)), "core:axe");
        service.spend(player, axe, 0.1);
        verify(blade).serializeAllComponentsToItemStack();
        assertEquals(1d, service.getTemper(null, sameBlade));
    }

    @Test
    @DisplayName("a profile can't be given a zero use or recovery time, and the presets get faster")
    void profilesAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> new TemperProfile(0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new TemperProfile(1, 0, 0));
        assertTrue(TemperProfile.slow().drainPerSecond() < TemperProfile.medium().drainPerSecond());
        assertTrue(TemperProfile.medium().drainPerSecond() < TemperProfile.mediumFast().drainPerSecond());
        assertTrue(TemperProfile.mediumFast().drainPerSecond() < TemperProfile.fast().drainPerSecond());
        assertTrue(TemperProfile.fast().recoversWhileStowed());
        assertFalse(TemperProfile.fast().recoveringWhileGrounded().recoversWhileStowed());
        assertFalse(TemperProfile.fast().recoveringWhileGrounded().canRecover(null));
    }

    private ItemInstance held(ItemInstance instance, String key) {
        final ItemStack stack = instance.getItemStack();
        when(inventory.getItemInMainHand()).thenReturn(stack);
        when(itemFactory.fromItemStack(stack)).thenReturn(Optional.of(instance));
        return instance;
    }

    private ItemInstance tempered(TemperComponent temper, String key) {
        final ItemInstance instance = mock(ItemInstance.class);
        final ItemStack stack = stack(key);
        when(instance.getComponent(TemperComponent.class)).thenReturn(Optional.of(temper));
        when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.empty());
        when(instance.getBaseItem()).thenReturn(mock(BaseItem.class));
        when(instance.getItemStack()).thenReturn(stack);
        return instance;
    }

    private static ItemStack stack(String key) {
        final PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(data.get(CoreNamespaceKeys.CUSTOM_ITEM_KEY, PersistentDataType.STRING)).thenReturn(key);
        final ItemMeta meta = mock(ItemMeta.class);
        when(meta.getPersistentDataContainer()).thenReturn(data);
        final ItemStack stack = mock(ItemStack.class);
        when(stack.getType()).thenReturn(Material.STONE);
        when(stack.getItemMeta()).thenReturn(meta);
        return stack;
    }

    @SuppressWarnings("unchecked")
    private DisplayObject<Component> actionBar() {
        final ArgumentCaptor<DisplayObject<Component>> captor = ArgumentCaptor.forClass(DisplayObject.class);
        verify(clients.search().online(player).getGamer().getActionBar()).add(anyInt(), captor.capture());
        return captor.getValue();
    }

    private Gamer gamer() {
        final Gamer gamer = mock(Gamer.class);
        when(gamer.getPlayer()).thenReturn(player);
        return gamer;
    }

    private <T extends PlayerEvent> T event(Class<T> type) {
        final T event = mock(type);
        when(event.getPlayer()).thenReturn(player);
        return event;
    }

    private InventoryOpenEvent opening() {
        final InventoryOpenEvent event = mock(InventoryOpenEvent.class);
        when(event.getPlayer()).thenReturn(player);
        return event;
    }

    private InventoryCloseEvent closing() {
        final InventoryCloseEvent event = mock(InventoryCloseEvent.class);
        when(event.getPlayer()).thenReturn(player);
        return event;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
