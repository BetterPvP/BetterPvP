package me.mykindos.betterpvp.champions.champions.skills.listeners;

import me.mykindos.betterpvp.champions.champions.builds.BuildManager;
import me.mykindos.betterpvp.champions.champions.roles.RoleManager;
import me.mykindos.betterpvp.champions.champions.skills.interaction.RunningSkills;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Clicks on doors and sponges keep the held item from being used. Skills themselves start on interactions, which skip
 * the click right after opening a door through the {@code DoorAccess} cooldown set here.
 */
@DisplayName("Clicking blocks with a skill weapon")
class SkillActivationListenerTest {

    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private ServerMock server;
    private PlayerMock player;
    private SkillActivationListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        listener = new SkillActivationListener(mock(BuildManager.class), mock(RoleManager.class), cooldowns,
                mock(RunningSkills.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("right clicking a door opens it without using the item, and holds skills back briefly")
    void doorsKeepTheirClick() {
        final PlayerInteractEvent event = clickBlock(block(Material.OAK_DOOR, 64));

        listener.onRightClickCancellations(event);

        assertEquals(Event.Result.DENY, event.useItemInHand());
        verify(cooldowns).use(player, "DoorAccess", 0.01, false);
    }

    @Test
    @DisplayName("right clicking a sponge underfoot keeps the item from being used, one overhead doesn't")
    void spongesUnderfootBlockTheItem() {
        player.setLocation(new Location(player.getWorld(), 0, 65, 0));

        final PlayerInteractEvent below = clickBlock(block(Material.SPONGE, 64));
        listener.onRightClickCancellations(below);
        final PlayerInteractEvent above = clickBlock(block(Material.SPONGE, 67));
        listener.onRightClickCancellations(above);

        assertEquals(Event.Result.DENY, below.useItemInHand());
        assertNotEquals(Event.Result.DENY, above.useItemInHand());
        verify(cooldowns, never()).use(any(), anyString(), Mockito.anyDouble(), Mockito.anyBoolean());
    }

    private PlayerInteractEvent clickBlock(Block block) {
        return new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, player.getInventory().getItemInMainHand(),
                block, BlockFace.UP, EquipmentSlot.HAND);
    }

    private Block block(Material type, int y) {
        final Block block = player.getWorld().getBlockAt(0, y, 0);
        block.setType(type);
        return block;
    }
}
