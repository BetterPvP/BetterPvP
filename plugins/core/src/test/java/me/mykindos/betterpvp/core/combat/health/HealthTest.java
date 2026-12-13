package me.mykindos.betterpvp.core.combat.health;

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import me.mykindos.betterpvp.core.effects.Effect;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.ItemStat;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.stat.StatTypes;
import me.mykindos.betterpvp.core.item.armor.ArmorEquipEvent;
import me.mykindos.betterpvp.core.item.armor.ArmorUnequipEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Health from gear: each armour piece's health stat and the health of the gems socketed in it add to the wearer's
 * maximum health, equipping keeps the wearer at the same share of their health, and natural regeneration scales with
 * the new maximum.
 */
class HealthTest {

    /** Health on the chestplate itself and on the gem socketed in it. */
    private static final double PIECE = 10;
    private static final double GEM = 4;

    private ServerMock server;
    private final ItemFactory items = mock(ItemFactory.class);
    private final EffectManager effects = mock(EffectManager.class);
    private EntityHealthService health;
    private HealthListener listener;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        when(items.fromArray(any())).thenAnswer(call -> {
            final List<ItemInstance> instances = new ArrayList<>();
            for (ItemStack stack : call.<ItemStack[]>getArgument(0)) {
                instances.add(stack == null || stack.getType().isAir() ? null : instance(stack.getType()));
            }
            return instances;
        });
        health = new EntityHealthService(items, effects);
        listener = new HealthListener(health);
        player = server.addPlayer("Steve");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A piece's health and its gems' health add to the base, and items without stats add nothing")
    void gearAddsHealth() {
        assertEquals(20, health.getMaxHealth(player));
        player.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        player.getInventory().setHelmet(new ItemStack(Material.LEATHER_HELMET));
        player.getInventory().setBoots(new ItemStack(Material.IRON_BOOTS));

        assertEquals(20 + PIECE + GEM, health.getMaxHealth(player));
        assertEquals(20, health.getHealth(player));
    }

    @Test
    @DisplayName("Equipping raises the maximum and keeps the same share of health, and unequipping takes it back")
    void equippingKeepsTheShare() {
        player.setHealth(10);
        player.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));

        listener.onEquipPlayer(new ArmorEquipEvent(player, new ItemStack(Material.DIAMOND_CHESTPLATE),
                EquipmentSlot.CHEST));

        assertEquals(34, maxHealth(player).getValue());
        assertEquals(17, player.getHealth(), 1.0E-6);
        assertEquals(20, player.getHealthScale());

        player.getInventory().setChestplate(null);
        listener.onUnequipPlayer(new ArmorUnequipEvent(player, new ItemStack(Material.DIAMOND_CHESTPLATE),
                EquipmentSlot.CHEST));
        assertEquals(20, maxHealth(player).getValue());
        assertEquals(10, player.getHealth(), 1.0E-6);

        player.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        listener.onJoin(new PlayerJoinEvent(player, Component.empty()));
        assertEquals(34, maxHealth(player).getValue());
    }

    @Test
    @DisplayName("Mobs are updated when they spawn or change gear, and armour stands are left alone")
    void mobsAndArmourStands() {
        final Zombie zombie = player.getWorld().spawn(player.getLocation(), Zombie.class);
        Objects.requireNonNull(zombie.getEquipment()).setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        final double base = maxHealth(zombie).getBaseValue();

        listener.onAdd(new CreatureSpawnEvent(zombie, CreatureSpawnEvent.SpawnReason.CUSTOM));
        assertEquals(base + PIECE + GEM, maxHealth(zombie).getValue());

        zombie.getEquipment().setChestplate(null);
        final EntityEquipmentChangedEvent changed = mock(EntityEquipmentChangedEvent.class);
        when(changed.getEntity()).thenReturn(zombie);
        listener.onArmorLiving(changed);
        assertEquals(base, maxHealth(zombie).getValue());

        final ArmorStand stand = player.getWorld().spawn(player.getLocation(), ArmorStand.class);
        final double standMax = maxHealth(stand).getValue();
        Objects.requireNonNull(stand.getEquipment()).setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        listener.onAdd(new CreatureSpawnEvent(stand, CreatureSpawnEvent.SpawnReason.CUSTOM));
        assertEquals(standMax, maxHealth(stand).getValue());
    }

    @Test
    @DisplayName("Regenerating from a full stomach heals a twentieth of the maximum, and other healing is untouched")
    void regeneration() {
        player.getInventory().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
        final EntityRegainHealthEvent fed = new EntityRegainHealthEvent(player, 1,
                EntityRegainHealthEvent.RegainReason.SATIATED);
        final EntityRegainHealthEvent potion = new EntityRegainHealthEvent(player, 1,
                EntityRegainHealthEvent.RegainReason.MAGIC);

        listener.onPlayerRegen(fed);
        listener.onPlayerRegen(potion);

        assertEquals((20 + PIECE + GEM) / 20, fed.getAmount(), 1.0E-6);
        assertEquals(1, potion.getAmount());
    }

    @Test
    @DisplayName("The base can be set and reset, and a health boost adds four per level")
    void baseAndBonus() {
        health.setBaseHealth(player, 30);
        assertEquals(30, maxHealth(player).getBaseValue());
        health.resetBaseHealth(player);
        assertEquals(maxHealth(player).getDefaultValue(), maxHealth(player).getBaseValue());

        assertEquals(0, health.getBonusHealth(player));
        final Effect boost = mock(Effect.class);
        when(boost.getAmplifier()).thenReturn(2);
        when(effects.getEffect(player, EffectTypes.HEALTH_BOOST)).thenReturn(Optional.of(boost));
        assertEquals(8, health.getBonusHealth(player));

        final LivingEntity noHealth = mock(LivingEntity.class);
        assertThrows(NullPointerException.class, () -> health.setBaseHealth(noHealth, 10));
        assertThrows(NullPointerException.class, () -> health.resetBaseHealth(noHealth));
        assertEquals(0, health.getHealth(new ItemStack[]{null}));
    }

    /** A chestplate carries health and a gem with more, and anything else is an item without stats. */
    private static ItemInstance instance(Material material) {
        final ItemInstance instance = mock(ItemInstance.class);
        if (material == Material.LEATHER_HELMET) {
            when(instance.getComponent(StatContainerComponent.class)).thenReturn(Optional.empty());
            return instance;
        }
        if (material != Material.DIAMOND_CHESTPLATE) {
            when(instance.getComponent(StatContainerComponent.class)).thenReturn(Optional.of(
                    new StatContainerComponent(List.of(new ItemStat<>(StatTypes.MELEE_ATTACK_SPEED, 0.1)))));
            when(instance.getComponent(SocketableContainerComponent.class)).thenReturn(Optional.empty());
            return instance;
        }
        when(instance.getComponent(StatContainerComponent.class)).thenReturn(Optional.of(
                new StatContainerComponent(List.of(new ItemStat<>(StatTypes.HEALTH, PIECE)))));
        final Socketable gem = mock(Socketable.class);
        when(gem.getStats()).thenReturn(List.of(new ItemStat<>(StatTypes.HEALTH, GEM),
                new ItemStat<>(StatTypes.MELEE_ATTACK_SPEED, 0.2)));
        final SocketableContainerComponent sockets = mock(SocketableContainerComponent.class);
        when(sockets.getSocketables()).thenReturn(List.of(gem));
        when(instance.getComponent(SocketableContainerComponent.class)).thenReturn(Optional.of(sockets));
        return instance;
    }

    private static AttributeInstance maxHealth(LivingEntity entity) {
        return Objects.requireNonNull(entity.getAttribute(Attribute.MAX_HEALTH));
    }
}
