package me.mykindos.betterpvp.core.block.impl.imbuement;

import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.imbuement.ImbuementRecipeRegistry;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.purity.PurityComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Placing items on the imbuement pedestal and taking them back")
class ImbuementPedestalClickTest {

    private ServerMock server;
    private PlayerMock player;
    private final ItemFactory itemFactory = mock(ItemFactory.class);
    private final ImbuementRecipeRegistry registry = mock(ImbuementRecipeRegistry.class);
    private final Socketable crystal = mock(Socketable.class);
    private final ItemInstance crystalInstance = mock(ItemInstance.class);
    private final ItemInstance axeInstance = mock(ItemInstance.class);
    private ImbuementPedestal pedestal;
    private ImbuementPedestalData data;
    private SmartBlockInstance block;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        when(registry.findRecipe(any())).thenReturn(Optional.empty());

        final SocketableItem crystalItem = mock(SocketableItem.class);
        when(crystalItem.getSocketable()).thenReturn(crystal);
        when(crystal.getDisplayName()).thenReturn(Component.text("Crystal"));
        when(crystal.canApply(any())).thenReturn(false); // refused, as an unimplemented or useless crystal is
        when(crystalInstance.getBaseItem()).thenReturn(crystalItem);
        when(crystalInstance.createItemStack()).thenAnswer(invocation -> new ItemStack(Material.AMETHYST_SHARD));

        final PurityComponent attuned = mock(PurityComponent.class);
        when(attuned.isAttuned()).thenReturn(true);
        when(axeInstance.getBaseItem()).thenReturn(mock(BaseItem.class));
        when(axeInstance.getComponent(PurityComponent.class)).thenReturn(Optional.of(attuned));
        when(axeInstance.getComponent(SocketableContainerComponent.class))
                .thenReturn(Optional.of(new SocketableContainerComponent(1, 1)));
        when(axeInstance.createItemStack()).thenAnswer(invocation -> new ItemStack(Material.IRON_AXE));

        when(itemFactory.fromItemStack(any())).thenAnswer(invocation -> {
            final ItemStack stack = invocation.getArgument(0);
            return switch (stack.getType()) {
                case AMETHYST_SHARD -> Optional.of(crystalInstance);
                case IRON_AXE -> Optional.of(axeInstance);
                default -> Optional.empty();
            };
        });

        pedestal = new ImbuementPedestal(itemFactory, registry);
        data = new ImbuementPedestalData(itemFactory, registry);
        block = mock(SmartBlockInstance.class);
        doReturn(data).when(block).getData();
        when(block.getLocation()).thenReturn(new Location(server.addSimpleWorld("altar"), 0, 64, 0));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the pedestal takes left clicks, so the start of a survival dig on it reaches it as one")
    void takesLeftClicks() {
        assertTrue(pedestal.takesLeftClicks());
    }

    @Test
    @DisplayName("a refused crystal placed after its item goes back to the hand, the rest of the stack with it")
    void refusedCrystalAfterItemGoesBack() {
        hold(new ItemStack(Material.IRON_AXE));
        assertTrue(rightClick());
        assertTrue(held().getType().isAir());

        hold(new ItemStack(Material.AMETHYST_SHARD, 2));
        assertTrue(rightClick());

        assertEquals(List.of(axeInstance), data.getItemManager().getItems());
        assertEquals(Material.AMETHYST_SHARD, held().getType());
        assertEquals(2, held().getAmount());
        assertNotNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("an item placed onto a crystal it refuses goes back, and the crystal waits to be taken off")
    void refusedItemAfterCrystalGoesBack() {
        hold(new ItemStack(Material.AMETHYST_SHARD));
        assertTrue(rightClick());
        // A crystal on its own refuses nothing yet, so it stays
        assertEquals(List.of(crystalInstance), data.getItemManager().getItems());
        assertTrue(held().getType().isAir());

        hold(new ItemStack(Material.IRON_AXE));
        assertTrue(rightClick());

        assertEquals(List.of(crystalInstance), data.getItemManager().getItems());
        assertEquals(Material.IRON_AXE, held().getType());
        assertNotNull(player.nextComponentMessage());
    }

    @Test
    @DisplayName("a crystal that goes on no item is refused on an empty pedestal, and one that may go on some stays")
    void standaloneRefusalOnAnEmptyPedestal() {
        when(crystal.getStandaloneRefusal()).thenReturn(Component.text("not in the game yet"));
        hold(new ItemStack(Material.AMETHYST_SHARD, 2));
        assertTrue(rightClick());

        assertFalse(data.hasItems());
        assertEquals(2, held().getAmount());
        assertNotNull(player.nextComponentMessage());

        when(crystal.getStandaloneRefusal()).thenReturn(null);
        assertTrue(rightClick());
        assertEquals(List.of(crystalInstance), data.getItemManager().getItems());
        assertEquals(1, held().getAmount());
    }

    @Test
    @DisplayName("a crystal the item takes stays on the pedestal with it, and only one is taken from a stack")
    void acceptedCrystalStays() {
        when(crystal.canApply(any())).thenReturn(true);
        hold(new ItemStack(Material.IRON_AXE));
        rightClick();
        hold(new ItemStack(Material.AMETHYST_SHARD, 3));
        rightClick();

        assertEquals(List.of(axeInstance, crystalInstance), data.getItemManager().getItems());
        assertEquals(2, held().getAmount());
    }

    @Test
    @DisplayName("left-click, or sneak + right-click with anything in hand, takes the last item back")
    void leftClickAndSneakRightClickTakeTheLastItemBack() {
        when(crystal.canApply(any())).thenReturn(true);
        hold(new ItemStack(Material.IRON_AXE));
        rightClick();
        hold(new ItemStack(Material.AMETHYST_SHARD));
        rightClick();

        hold(new ItemStack(Material.DIRT));
        player.setSneaking(true);
        assertTrue(rightClick());
        assertEquals(List.of(axeInstance), data.getItemManager().getItems());
        assertTrue(player.getInventory().contains(Material.AMETHYST_SHARD));
        assertEquals(Material.DIRT, held().getType());

        player.setSneaking(false);
        assertTrue(pedestal.handleClick(block, player, Action.LEFT_CLICK_BLOCK));
        assertFalse(data.hasItems());
        assertTrue(player.getInventory().contains(Material.IRON_AXE));
    }

    @Test
    @DisplayName("left-click on an empty pedestal isn't taken, so it breaks like any block")
    void leftClickOnAnEmptyPedestalIsNotTaken() {
        assertFalse(pedestal.handleClick(block, player, Action.LEFT_CLICK_BLOCK));
        player.setSneaking(true);
        assertFalse(rightClick());
    }

    private boolean rightClick() {
        return pedestal.handleClick(block, player, Action.RIGHT_CLICK_BLOCK);
    }

    private void hold(ItemStack stack) {
        player.getEquipment().setItemInMainHand(stack);
    }

    private ItemStack held() {
        return player.getEquipment().getItemInMainHand();
    }
}
