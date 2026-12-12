package me.mykindos.betterpvp.core.interaction.actor;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.energy.EnergyService;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Who is using an interaction: a player, with energy and effects, or any other living entity. */
class InteractionActorsTest {

    private final EnergyService energy = mock(EnergyService.class);
    private final EffectManager effects = mock(EffectManager.class);
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void aPlayerActorReadsThePlayersOwnState() {
        final InteractionActor actor = new PlayerInteractionActor(player, mock(Client.class), energy, effects);

        assertTrue(actor.isPlayer());
        assertSame(player, actor.getEntity());
        assertEquals(player.getUniqueId(), actor.getUniqueId());
        assertEquals(player.getLocation(), actor.getLocation());
        assertTrue(actor.isValid());

        player.setSneaking(true);
        player.setSprinting(true);
        assertTrue(actor.isSneaking());
        assertTrue(actor.isSprinting());

        player.setHealth(0);
        assertFalse(actor.isValid(), "a dead player can't act");
    }

    @Test
    void aPlayersEnergyAndEffectsComeFromTheirServices() {
        final InteractionActor actor = new PlayerInteractionActor(player, mock(Client.class), energy, effects);
        when(energy.getEnergy(player.getUniqueId())).thenReturn(40.0);
        when(energy.use(player, "Slam", 30, true)).thenReturn(true);
        when(effects.hasEffect(player, EffectTypes.SILENCE)).thenReturn(true);

        assertTrue(actor.hasEnergy(40));
        assertFalse(actor.hasEnergy(41));
        assertTrue(actor.useEnergy("Slam", 30, true));
        verify(energy).use(player, "Slam", 30, true);
        assertTrue(actor.isSilenced());
        when(effects.hasEffect(player, EffectTypes.STUN)).thenReturn(true);
        assertTrue(actor.isStunned());
    }

    @Test
    void anEntityActorNeverSneaksAndHasNoClient() {
        final Zombie zombie = server.addSimpleWorld("world").spawn(server.getWorld("world").getSpawnLocation(), Zombie.class);
        when(effects.hasEffect(zombie, EffectTypes.STUN)).thenReturn(true);
        final InteractionActor actor = new EntityInteractionActor(zombie, effects);

        assertFalse(actor.isPlayer());
        assertNull(actor.getClient());
        assertFalse(actor.isSneaking());
        assertFalse(actor.isSprinting());
        assertTrue(actor.isStunned());
        assertTrue(actor.isValid());

        zombie.setHealth(0);
        assertFalse(actor.isValid());
    }
}
