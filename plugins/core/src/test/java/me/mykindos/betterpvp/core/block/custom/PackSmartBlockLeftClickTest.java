package me.mykindos.betterpvp.core.block.custom;

import me.mykindos.betterpvp.core.block.SmartBlock;
import me.mykindos.betterpvp.core.block.SmartBlockInstance;
import me.mykindos.betterpvp.core.block.SmartBlockInteractEvent;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The block-break framework swallows survival dig packets, so a survival left click on a smart block only shows up as
 * the {@link BlockDamageEvent} of a starting dig; a creative one raises the interact and is then destroyed regardless.
 */
@DisplayName("A left click reaches a pack-drawn smart block in survival and creative")
class PackSmartBlockLeftClickTest {

    private ServerMock server;
    private PlayerMock player;
    private Block handle;
    private final SmartBlock type = mock(SmartBlock.class);
    private final PackSmartBlockFactory factory = mock(PackSmartBlockFactory.class);
    private PackSmartBlockInteractionService service;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        handle = server.addSimpleWorld("world").getBlockAt(0, 64, 0);
        handle.setType(Material.BARRIER);
        final SmartBlockInstance instance = new SmartBlockInstance(type, handle, null);
        when(factory.from(any(Block.class))).thenReturn(Optional.of(instance));
        when(type.takesLeftClicks()).thenReturn(true);
        service = new PackSmartBlockInteractionService(factory, mock(NoteBlockStates.class), mock(ItemFactory.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("in survival, the start of a dig is the left click, and a block that takes it isn't dug")
    void survivalDigIsALeftClick() {
        when(type.handleClick(any(), eq(player), eq(Action.LEFT_CLICK_BLOCK))).thenReturn(true);

        final BlockDamageEvent dig = damage();
        service.onDamage(dig);

        assertTrue(dig.isCancelled());
        verify(type).handleClick(any(), eq(player), eq(Action.LEFT_CLICK_BLOCK));
    }

    @Test
    @DisplayName("a block that doesn't take the left click is dug as usual")
    void untakenLeftClickDigs() {
        final BlockDamageEvent dig = damage();
        service.onDamage(dig);
        assertFalse(dig.isCancelled());
    }

    @Test
    @DisplayName("a dig on a block with no use for a left click is just a dig: no click and no interaction")
    void digOnABlockThatTakesNoLeftClicks() {
        when(type.takesLeftClicks()).thenReturn(false);

        final BlockDamageEvent dig = damage();
        service.onDamage(dig);

        assertFalse(dig.isCancelled());
        server.getPluginManager().assertEventNotFired(SmartBlockInteractEvent.class);
        verify(type, never()).handleClick(any(), any(), any());
    }

    @Test
    @DisplayName("a left click reported by both the interact and the dig reaches the block once a tick")
    void oneLeftClickATick() {
        when(type.handleClick(any(), eq(player), eq(Action.LEFT_CLICK_BLOCK))).thenReturn(true);

        final PlayerInteractEvent interact = leftClick();
        service.onInteract(interact);
        final BlockDamageEvent dig = damage();
        service.onDamage(dig);

        assertEquals(Event.Result.DENY, interact.useInteractedBlock());
        assertTrue(dig.isCancelled());
        verify(type, times(1)).handleClick(any(), eq(player), eq(Action.LEFT_CLICK_BLOCK));

        server.getScheduler().performOneTick();
        service.onDamage(damage());
        verify(type, times(2)).handleClick(any(), eq(player), eq(Action.LEFT_CLICK_BLOCK));
    }

    @Test
    @DisplayName("in creative, the destroy that follows a left click the block took doesn't happen")
    void creativeDestroyWaitsForATakenLeftClick() {
        player.setGameMode(GameMode.CREATIVE);
        when(type.handleClick(any(), eq(player), eq(Action.LEFT_CLICK_BLOCK))).thenReturn(true);

        service.onInteract(leftClick());
        final BlockBreakEvent destroy = new BlockBreakEvent(handle, player);
        service.onBreak(destroy);
        assertTrue(destroy.isCancelled());
        verify(factory, never()).breakBlock(any(), any());

        // A later destroy, once the block no longer takes the click, goes ahead
        when(type.handleClick(any(), eq(player), eq(Action.LEFT_CLICK_BLOCK))).thenReturn(false);
        server.getScheduler().performOneTick();
        service.onInteract(leftClick());
        final BlockBreakEvent later = new BlockBreakEvent(handle, player);
        service.onBreak(later);
        verify(factory).breakBlock(eq(player), any());
    }

    private BlockDamageEvent damage() {
        return new BlockDamageEvent(player, handle, BlockFace.UP, new ItemStack(Material.AIR), false);
    }

    private PlayerInteractEvent leftClick() {
        return new PlayerInteractEvent(player, Action.LEFT_CLICK_BLOCK, new ItemStack(Material.AIR), handle,
                BlockFace.UP, EquipmentSlot.HAND);
    }
}
