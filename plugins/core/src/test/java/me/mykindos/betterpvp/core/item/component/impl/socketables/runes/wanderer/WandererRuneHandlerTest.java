package me.mykindos.betterpvp.core.item.component.impl.socketables.runes.wanderer;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Wanderer armour speeds its wearer up while they're out of combat")
class WandererRuneHandlerTest {

    private ServerMock server;
    private PlayerMock player;
    private final DamageLogManager damageLogs = mock(DamageLogManager.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ComponentLookupService lookup = mock(ComponentLookupService.class);
    private final WandererRune rune = new WandererRune(() -> null);
    private final Gamer gamer = mock(Gamer.class);
    private WandererRuneHandler handler;
    private boolean wearingRune;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        when(clients.search().online(player).getGamer()).thenReturn(gamer);
        when(lookup.getComponent(any(ItemStack.class), eq(SocketableContainerComponent.class))).thenAnswer(invocation -> {
            final ItemStack item = invocation.getArgument(0);
            return item.getType() == Material.LEATHER_BOOTS
                    ? Optional.of(new SocketableContainerComponent(1, 1, wearingRune ? List.of(rune) : List.of()))
                    : Optional.empty();
        });
        handler = new WandererRuneHandler(damageLogs, clients, rune, lookup);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a player wearing the rune, out of combat and undamaged, gets the speed bonus once")
    void outOfCombatSpeedsUp() {
        wear(true);

        handler.onTick();
        handler.onTick();

        assertEquals(rune.getSpeed(), speed().getModifier(WandererRune.KEY).getAmount());
        assertEquals(1, speed().getModifiers().stream().filter(m -> m.getKey().equals(WandererRune.KEY)).count());
    }

    @Test
    @DisplayName("combat or a recent attacker takes the bonus away")
    void combatTakesItAway() {
        wear(true);
        handler.onTick();

        when(gamer.isInCombat()).thenReturn(true);
        handler.onTick();
        assertNull(speed().getModifier(WandererRune.KEY));

        when(gamer.isInCombat()).thenReturn(false);
        final DamageLog hit = mock(DamageLog.class);
        when(hit.getDamager()).thenReturn(mock(LivingEntity.class));
        when(damageLogs.getLastDamager(player)).thenReturn(hit);
        handler.onTick();
        assertNull(speed().getModifier(WandererRune.KEY));

        when(damageLogs.getLastDamager(player)).thenReturn(null);
        handler.onTick();
        assertNotNull(speed().getModifier(WandererRune.KEY));
    }

    @Test
    @DisplayName("taking the armour off, or going offline, removes the bonus and stops tracking")
    void unequippingRemovesIt() {
        wear(true);
        handler.onTick();

        wear(false);
        assertNull(speed().getModifier(WandererRune.KEY));
        handler.onTick();
        assertNull(speed().getModifier(WandererRune.KEY));

        wear(true);
        handler.onTick();
        player.disconnect();
        handler.onTick();
        assertNull(speed().getModifier(WandererRune.KEY));
    }

    private void wear(boolean withRune) {
        wearingRune = withRune;
        player.getEquipment().setBoots(ItemStack.of(Material.LEATHER_BOOTS));
        final EntityEquipmentChangedEvent event = mock(EntityEquipmentChangedEvent.class);
        when(event.getEntity()).thenReturn(player);
        handler.onEquip(event);
    }

    private AttributeInstance speed() {
        return player.getAttribute(Attribute.MOVEMENT_SPEED);
    }
}
