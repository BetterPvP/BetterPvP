package me.mykindos.betterpvp.core.item.protection;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.Style;
import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("A protected item has to be dropped several times in a row before it leaves the player")
class DropProtectionTest {

    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ItemFactory items = mock(ItemFactory.class);
    private ServerMock server;
    private PlayerMock player;
    private DropProtectionController controller;
    private DropProtectionListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        final Core core = mock(Core.class);
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        config.set("items.drop-protection.required-drops", 3);
        when(core.getConfig()).thenReturn(config);
        controller = new DropProtectionController(core);
        controller.reload();
        listener = new DropProtectionListener(controller, clients, items);
        protectionOn(true);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the subtitle counting the drops left is in the player's language")
    void subtitleIsTranslated() {
        final Component subtitle = listener.getSubtitle(new DropProtectionStatus(mock(ItemInstance.class), 2));

        final TranslatableComponent translatable = assertInstanceOf(TranslatableComponent.class, subtitle);
        assertEquals("core.drop-protection.subtitle", translatable.key());
        assertEquals(Component.text(2), translatable.arguments().getFirst().asComponent().style(Style.empty()));
    }

    @Test
    @DisplayName("the first drop starts the count, and the item only leaves after that many more drops of it")
    void dropsCountDownToRelease() {
        final ItemStack sword = protectedItem(Material.DIAMOND_SWORD);

        final List<Boolean> cancelled = new ArrayList<>();
        for (int press = 0; press < 4; press++) {
            cancelled.add(drop(sword).isCancelled());
        }

        assertEquals(List.of(true, true, true, false), cancelled);
        assertNull(controller.getStatus(player.getUniqueId()));
    }

    @Test
    @DisplayName("dropping a different item starts the count again for that item")
    void anotherItemRestartsTheCount() {
        final ItemStack sword = protectedItem(Material.DIAMOND_SWORD);
        final ItemStack axe = protectedItem(Material.DIAMOND_AXE);

        drop(sword);
        drop(sword);
        assertEquals(2, controller.getStatus(player.getUniqueId()).getRemainingDrops());

        drop(axe);
        assertEquals(3, controller.getStatus(player.getUniqueId()).getRemainingDrops());
    }

    @Test
    @DisplayName("stackable items, items without an id, players who turned it off and drops from the inventory screen go straight out")
    void otherDropsAreLeftAlone() {
        when(items.fromItemStack(any())).thenAnswer(invocation -> Optional.of(instance(invocation.getArgument(0), false)));
        assertFalse(drop(new ItemStack(Material.COBBLESTONE)).isCancelled());
        assertFalse(drop(new ItemStack(Material.IRON_SWORD)).isCancelled());

        final ItemStack sword = protectedItem(Material.DIAMOND_SWORD);
        protectionOn(false);
        assertFalse(drop(sword).isCancelled());

        protectionOn(true);
        final InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getAction()).thenReturn(InventoryAction.DROP_ONE_SLOT);
        when(click.getWhoClicked()).thenReturn(player);
        listener.onInventoryDrop(click);
        assertFalse(drop(sword).isCancelled());
        assertTrue(drop(sword).isCancelled());

        listener.onInventoryDrop(click);
        listener.onQuit(new PlayerQuitEvent(player, (String) null));
        assertTrue(drop(sword).isCancelled());
    }

    @Test
    @DisplayName("while counting, the player is shown how many drops are left, until they go offline")
    void theCountIsShownWhileOnline() {
        drop(protectedItem(Material.DIAMOND_SWORD));

        listener.ticker();
        verify(clients.search().online(player).getGamer().getTitleQueue()).add(anyInt(), any());

        player.disconnect();
        listener.ticker();
        assertTrue(controller.getStatuses().isEmpty());
    }

    private PlayerDropItemEvent drop(ItemStack stack) {
        final Item dropped = player.getWorld().dropItem(player.getLocation(), stack);
        final PlayerDropItemEvent event = new PlayerDropItemEvent(player, dropped);
        listener.onDrop(event);
        return event;
    }

    private ItemStack protectedItem(Material material) {
        final ItemStack stack = new ItemStack(material);
        final ItemInstance instance = instance(stack, true);
        when(items.fromItemStack(stack)).thenReturn(Optional.of(instance));
        return stack;
    }

    private static ItemInstance instance(ItemStack stack, boolean hasId) {
        final ItemInstance instance = mock(ItemInstance.class);
        final UUIDProperty id = mock(UUIDProperty.class);
        when(instance.getItemStack()).thenReturn(stack);
        when(instance.getComponent(UUIDProperty.class)).thenReturn(hasId ? Optional.of(id) : Optional.empty());
        return instance;
    }

    private void protectionOn(boolean enabled) {
        when(clients.search().online(player).getProperty(ClientProperty.DROP_PROTECTION_ENABLED))
                .thenReturn(Optional.of(enabled));
    }
}
