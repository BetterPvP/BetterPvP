package me.mykindos.betterpvp.core.effects;

import me.mykindos.betterpvp.core.Core;
import org.bukkit.Location;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The effect types load without a running plugin, so anything that uses one, an item's ability say, can be tested
 * without standing Core up. The plugin an effect needs comes from its {@link EffectContext} when it applies.
 */
class EffectTypesLoadTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theEffectTypesLoadWithoutAPlugin() {
        assertFalse(EffectTypes.getEffectTypes().isEmpty());
        assertTrue(EffectTypes.getEffectTypes().contains(EffectTypes.VANISH));
    }

    @Test
    void vanishEndsUnderTheContextsPlugin() {
        // A mob, as MockBukkit can't take a player off the player list, which vanish also does
        final Zombie vanished = server.addSimpleWorld("world").spawn(new Location(null, 0, 64, 0), Zombie.class);
        final PlayerMock viewer = server.addPlayer();
        final Core core = mock(Core.class);
        final EffectContext context = mock(EffectContext.class);
        when(context.core()).thenReturn(core);
        final Effect effect = new Effect(vanished.getUniqueId().toString(), vanished, EffectTypes.VANISH, "Vanish", 1,
                10_000, false, false, null);
        // Applying vanish goes through the server's own potion classes, so the hiding it does is done here instead
        viewer.hideEntity(core, vanished);

        EffectTypes.VANISH.onExpire(vanished, effect, false, context);

        assertTrue(viewer.canSee(vanished), "shown again under the plugin that hid it");
    }
}
