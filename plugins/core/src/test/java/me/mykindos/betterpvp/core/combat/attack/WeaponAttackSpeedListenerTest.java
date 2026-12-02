package me.mykindos.betterpvp.core.combat.attack;

import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.stat.ItemStat;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

/**
 * A wielder's attack speed is the speed of the weapon in their main hand: the base speed, raised by the weapon's attack
 * speed stat, whatever the held item's own modifiers are, and left alone when attack cooldowns are off.
 */
class WeaponAttackSpeedListenerTest {

    private ServerMock server;
    private Player player;
    /** MockBukkit gives players no attack speed attribute, so the player carries one of the vanilla default. */
    private final AttributeInstance attackSpeed = new AttributeInstanceMock(Attribute.ATTACK_SPEED, 4.0);
    private final ItemFactory items = mock(ItemFactory.class);
    private final MeleeCombatSettings settings = mock(MeleeCombatSettings.class);
    private WeaponAttackSpeedListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = spy(server.addPlayer("Steve"));
        doReturn(attackSpeed).when(player).getAttribute(Attribute.ATTACK_SPEED);
        when(items.fromItemStack(any(ItemStack.class))).thenAnswer(call -> {
            final ItemStack stack = call.getArgument(0);
            if (stack.getType() != Material.DIAMOND_SWORD) {
                return Optional.empty();
            }
            final ItemInstance sword = mock(ItemInstance.class);
            when(sword.getComponent(StatContainerComponent.class)).thenReturn(Optional.of(
                    new StatContainerComponent(List.of(new ItemStat<>(StatTypes.MELEE_ATTACK_SPEED, 0.5)))));
            return Optional.of(sword);
        });
        when(settings.isAttackCooldownEnabled()).thenReturn(true);
        // Disabled, so the next-tick update runs straight away
        listener = new WeaponAttackSpeedListener(mock(Core.class), items, settings);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Joining lands on the base speed, and a weapon with an attack speed stat raises it")
    void weaponRaisesTheSpeed() {
        listener.onJoin(new PlayerJoinEvent(player, Component.empty()));
        assertEquals(MeleeCombatSettings.BASE_ATTACK_SPEED, attackSpeed().getValue(), 1.0E-6);

        player.getInventory().setItemInMainHand(new ItemStack(Material.DIAMOND_SWORD));
        listener.onItemHeld(new PlayerItemHeldEvent(player, 1, 0));
        assertEquals(MeleeCombatSettings.BASE_ATTACK_SPEED * 1.5, attackSpeed().getValue(), 1.0E-6);

        player.getInventory().setItemInMainHand(new ItemStack(Material.STICK));
        listener.onSwapHands(new PlayerSwapHandItemsEvent(player, new ItemStack(Material.STICK), new ItemStack(Material.AIR)));
        assertEquals(MeleeCombatSettings.BASE_ATTACK_SPEED, attackSpeed().getValue(), 1.0E-6);
    }

    @Test
    @DisplayName("Only a change to the held slot updates the speed, and respawning applies it again")
    void slotChangesAndRespawns() {
        player.getInventory().setHeldItemSlot(0);
        player.getInventory().setItem(3, new ItemStack(Material.DIAMOND_SWORD));
        listener.onSlotChange(slotChange(3));
        final double before = attackSpeed().getValue();
        assertNotEquals(MeleeCombatSettings.BASE_ATTACK_SPEED * 1.5, before, 1.0E-6);

        player.getInventory().setItem(0, new ItemStack(Material.DIAMOND_SWORD));
        listener.onSlotChange(slotChange(0));
        assertEquals(MeleeCombatSettings.BASE_ATTACK_SPEED * 1.5, attackSpeed().getValue(), 1.0E-6);

        final PlayerRespawnEvent respawn = mock(PlayerRespawnEvent.class);
        when(respawn.getPlayer()).thenReturn(player);
        // Respawning rebuilds the player without their transient modifiers
        new ArrayList<>(attackSpeed().getModifiers()).forEach(attackSpeed()::removeModifier);
        listener.onRespawn(respawn);
        assertEquals(MeleeCombatSettings.BASE_ATTACK_SPEED * 1.5, attackSpeed().getValue(), 1.0E-6);
    }

    @Test
    @DisplayName("With attack cooldowns off the weapon's modifier is taken away, and an offline player is skipped")
    void cooldownsOffAndOffline() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.DIAMOND_SWORD));
        listener.onJoin(new PlayerJoinEvent(player, Component.empty()));
        when(settings.isAttackCooldownEnabled()).thenReturn(false);

        listener.onItemHeld(new PlayerItemHeldEvent(player, 1, 0));
        assertEquals(attackSpeed().getBaseValue(), attackSpeed().getValue(), 1.0E-6);

        when(settings.isAttackCooldownEnabled()).thenReturn(true);
        doReturn(false).when(player).isOnline();
        listener.onItemHeld(new PlayerItemHeldEvent(player, 1, 0));
        assertEquals(attackSpeed().getBaseValue(), attackSpeed().getValue(), 1.0E-6);
    }

    private AttributeInstance attackSpeed() {
        return attackSpeed;
    }

    /** MockBukkit can't build the event, as it can't map an inventory slot to a view slot. */
    private PlayerInventorySlotChangeEvent slotChange(int slot) {
        final PlayerInventorySlotChangeEvent event = mock(PlayerInventorySlotChangeEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getSlot()).thenReturn(slot);
        return event;
    }
}
