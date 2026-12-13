package me.mykindos.betterpvp.game.impl.ctf.model;

import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.framework.hat.PacketHatController;
import me.mykindos.betterpvp.game.framework.model.stats.StatManager;
import me.mykindos.betterpvp.game.impl.ctf.controller.FlagInventoryCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The flag as a hat, and what its teardown gives back to a carrier. Applying the carrier's effects and the banner item
 * need Core loaded, which a plugin harness gives and these rules do not, so they stay with the playtest.
 */
@DisplayName("A flag's hat")
class FlagPlayerHandlerTest {

    private final PacketHatController hats = mock(PacketHatController.class);
    private final EffectManager effects = mock(EffectManager.class);
    private final Flag flag = mock(Flag.class);
    private final FlagInventoryCache cache = mock(FlagInventoryCache.class);
    private final StatManager stats = mock(StatManager.class);
    private ServerMock server;
    private FlagPlayerHandler handler;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        handler = new FlagPlayerHandler(flag, cache, hats, effects, stats);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("is worn by nobody but the carrier")
    void nobodyElseWearsIt() {
        when(flag.getHolder()).thenReturn(server.addPlayer());

        assertNull(handler.apply(server.addPlayer()));
    }

    @Test
    @DisplayName("registers while the match runs, and with nobody carrying, unregisters without touching effects")
    void registersAsAHat() {
        handler.setup();
        verify(hats).addProvider(-100, handler);

        handler.tearDown();
        verify(hats).removeProvider(handler);
        verifyNoInteractions(effects);
    }

    @Test
    @DisplayName("torn down mid-carry, takes every carrier effect off and refunds the hotbar, without counting a drop")
    void tearDownMidCarryReleasesTheCarrier() {
        final PlayerMock carrier = server.addPlayer();
        when(flag.getHolder()).thenReturn(carrier);

        handler.tearDown();

        verify(effects).removeEffect(eq(carrier), any(), eq("FlagSlowness"));
        verify(effects).removeEffect(eq(carrier), any(), eq("FlagSilence"));
        verify(effects).removeEffect(eq(carrier), any(), eq("FlagGlowing"));
        verify(cache).refundInventory(carrier);
        verifyNoInteractions(stats);
    }
}
