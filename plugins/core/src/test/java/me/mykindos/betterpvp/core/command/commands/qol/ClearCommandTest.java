package me.mykindos.betterpvp.core.command.commands.qol;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.logging.item.RecordedItemTrail;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Clearing an inventory: the admin's own or a named player's, told to staff, and an inventory holding untracked items
 * only is cleared at once.
 */
class ClearCommandTest {

    private ServerMock server;
    private final ClientManager clientManager = mock(ClientManager.class);
    private final ItemFactory factory = mock(ItemFactory.class);
    private ClearCommand command;
    private PlayerMock admin;
    private Client client;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        command = new ClearCommand(factory, mock(ItemRegistry.class), new RecordedItemTrail(mock(ItemRegistry.class)).trail(), clientManager);
        admin = server.addPlayer("Admin");
        final String id = admin.getUniqueId().toString();
        client = new Client(1, new Gamer(1, id), id, "Admin", Rank.ADMIN);
        final ItemInstance plain = mock(ItemInstance.class);
        when(plain.getComponent(UUIDProperty.class)).thenReturn(Optional.empty());
        when(factory.fromArray(any())).thenAnswer(call -> Arrays.stream((ItemStack[]) call.getArgument(0))
                .map(stack -> stack == null ? null : plain).toList());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("With no name the admin's own inventory is cleared, and staff are told who cleared whose")
    void clearsOwnInventory() {
        admin.getInventory().addItem(new ItemStack(Material.DIRT, 10));

        command.execute(admin, client);

        assertTrue(admin.getInventory().isEmpty());
        final ArgumentCaptor<Component> told = ArgumentCaptor.forClass(Component.class);
        verify(clientManager).sendMessageToRank(eq("core.prefix.clear"), told.capture(), eq(Rank.TRIAL_MOD));
        assertEquals("core.command.clear.success", ((TranslatableComponent) told.getValue()).key());
    }

    @Test
    @DisplayName("A named player's inventory is cleared, an unknown name does nothing, and two names show usage")
    void clearsAnotherPlayer() {
        final PlayerMock target = server.addPlayer("Alex");
        target.getInventory().addItem(new ItemStack(Material.STONE, 5));
        admin.getInventory().addItem(new ItemStack(Material.DIRT));

        command.execute(admin, client, "Nobody");
        verify(clientManager, never()).sendMessageToRank(any(), any(Component.class), any());
        command.execute(admin, client, "Alex", "Steve");
        assertEquals("core.command.clear.usage", key(admin.nextComponentMessage()));

        command.execute(admin, client, "Alex");

        assertTrue(target.getInventory().isEmpty());
        assertTrue(admin.getInventory().contains(Material.DIRT), "only the target's inventory goes");
        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
