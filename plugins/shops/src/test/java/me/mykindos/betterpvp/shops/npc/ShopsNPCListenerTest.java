package me.mykindos.betterpvp.shops.npc;

import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.npc.NPC;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerFishEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A shopkeeper can't be hurt or hooked, and every other entity can. */
class ShopsNPCListenerTest {

    private final SceneObjectRegistry registry = mock(SceneObjectRegistry.class);
    private final ShopsNPCListener listener = new ShopsNPCListener(registry);
    private final Entity shopkeeper = mock(Entity.class);
    private final Entity stranger = mock(Entity.class);

    @BeforeEach
    void setUp() {
        final UUID shopkeeperId = UUID.randomUUID();
        when(shopkeeper.getUniqueId()).thenReturn(shopkeeperId);
        when(stranger.getUniqueId()).thenReturn(UUID.randomUUID());
        final NPC npc = mock(NPC.class);
        when(npc.getFactory()).thenReturn(mock(ShopkeeperNPCFactory.class));
        when(registry.getObject(shopkeeperId)).thenReturn(npc);
    }

    @Test
    void aShopkeeperCannotBeDamaged() {
        final DamageEvent hit = mock(DamageEvent.class);
        when(hit.getDamagee()).thenReturn(shopkeeper);

        listener.onDamage(hit);

        verify(hit).cancel("shops.listener.npc.cannot-damage");
    }

    @Test
    void anyoneElseCanBeDamaged() {
        final DamageEvent hit = mock(DamageEvent.class);
        when(hit.getDamagee()).thenReturn(stranger);

        listener.onDamage(hit);

        verify(hit, never()).cancel(anyString());
    }

    @Test
    void aShopkeeperCannotBeReeledIn() {
        assertTrue(fish(shopkeeper).isCancelled());
        assertFalse(fish(stranger).isCancelled());
    }

    private PlayerFishEvent fish(Entity caught) {
        final PlayerFishEvent event = new PlayerFishEvent(mock(Player.class), caught, mock(FishHook.class),
                PlayerFishEvent.State.CAUGHT_ENTITY);
        listener.onCatch(event);
        return event;
    }
}
