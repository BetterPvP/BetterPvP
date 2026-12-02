package me.mykindos.betterpvp.core.loot.session;

import me.mykindos.betterpvp.core.loot.LootTable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class LootSessionEndTest {

    private PlayerMock player;
    private final LootTable table = LootTable.builder().id("test").build();

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void endingASessionTakesItOffThePlayersScope() {
        final LootSessionController controller = new LootSessionController();
        final LootSession first = controller.resolve(player, table, () -> LootSession.newSession(table, player));
        assertSame(first, controller.resolve(player, table, () -> LootSession.newSession(table, player)));

        first.end();

        assertNotSame(first, controller.resolve(player, table, () -> LootSession.newSession(table, player)));
    }

    @Test
    void endingASessionNoControllerHeldIsHarmless() {
        assertDoesNotThrow(() -> LootSession.newSession(table, player).end());
    }
}
