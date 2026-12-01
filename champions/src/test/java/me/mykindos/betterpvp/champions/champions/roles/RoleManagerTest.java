package me.mykindos.betterpvp.champions.champions.roles;

import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeCause;
import me.mykindos.betterpvp.champions.champions.roles.events.RoleChangeEvent;
import me.mykindos.betterpvp.champions.item.component.armor.RoleArmorResolver;
import me.mykindos.betterpvp.champions.properties.ChampionsProperty;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.champions.Role;
import me.mykindos.betterpvp.core.combat.health.EntityHealthService;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which role each entity holds, what changing it does to the entity, and what a player keeps across sessions. */
@DisplayName("The role an entity holds")
class RoleManagerTest {

    private final EntityHealthService health = mock(EntityHealthService.class);
    private final RoleArmorResolver armor = mock(RoleArmorResolver.class);
    private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
    private final ItemFactory items = mock(ItemFactory.class, RETURNS_DEEP_STUBS);
    private final RoleManager roles = new RoleManager(mock(RoleRepository.class), clients, health, items, armor);
    private final List<RoleChangeEvent> changes = new ArrayList<>();
    private boolean cancelChanges;
    private MockedStatic<Bukkit> bukkit;
    // A real ItemStack needs a running server, and the armor handed out only has to reach the equipment
    private MockedConstruction<ItemStack> itemStacks;

    private final LivingEntity zombie = mock(LivingEntity.class);
    private final EntityEquipment equipment = mock(EntityEquipment.class);
    private final ItemStack empty = mock(ItemStack.class);

    @BeforeEach
    void setUp() {
        final PluginManager plugins = mock(PluginManager.class);
        doAnswer(call -> {
            final Event event = call.getArgument(0);
            if (event instanceof RoleChangeEvent change) {
                changes.add(change);
                change.setCancelled(cancelChanges);
            }
            return null;
        }).when(plugins).callEvent(any());
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
        itemStacks = mockConstruction(ItemStack.class);

        when(empty.isEmpty()).thenReturn(true);
        when(zombie.getEquipment()).thenReturn(equipment);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            when(equipment.getItem(slot)).thenReturn(empty);
        }
        when(armor.rolesFor(any())).thenReturn(Set.of());
    }

    @AfterEach
    void tearDown() {
        itemStacks.close();
        bukkit.close();
    }

    @Test
    @DisplayName("equipping a role stores it, sets the role's health and dresses every empty armor slot")
    void equippingARoleDressesTheEntity() {
        assertTrue(roles.equipRole(zombie, Role.KNIGHT));

        assertEquals(Optional.of(Role.KNIGHT), roles.getRole(zombie));
        assertTrue(roles.hasRole(zombie, Role.KNIGHT));
        assertTrue(roles.getLivingEntities().contains(zombie));
        verify(health).setBaseHealth(zombie, Role.KNIGHT.getHealth());
        verify(equipment).setItem(eq(EquipmentSlot.HEAD), any());
        verify(equipment).setItem(eq(EquipmentSlot.FEET), any());
        final RoleChangeEvent change = changes.getFirst();
        assertEquals(Role.KNIGHT, change.getRole());
        assertEquals(null, change.getPrevious());
        assertEquals(RoleChangeCause.EXTERNAL, change.getCause());
    }

    @Test
    @DisplayName("a piece of the role's kit stays on, and a piece that is not drops to the ground")
    void kitPiecesStayAndOthersDrop() {
        final ItemStack reinforcedHelmet = mock(ItemStack.class);
        final ItemStack wrongChestplate = mock(ItemStack.class);
        when(equipment.getItem(EquipmentSlot.HEAD)).thenReturn(reinforcedHelmet);
        when(equipment.getItem(EquipmentSlot.CHEST)).thenReturn(wrongChestplate);
        when(armor.rolesFor(reinforcedHelmet)).thenReturn(Set.of(Role.KNIGHT));
        final World world = mock(World.class);
        final Location location = mock(Location.class);
        when(zombie.getWorld()).thenReturn(world);
        when(zombie.getLocation()).thenReturn(location);

        roles.equipRole(zombie, Role.KNIGHT);

        verify(equipment, never()).setItem(eq(EquipmentSlot.HEAD), any());
        verify(world).dropItemNaturally(location, wrongChestplate);
        verify(equipment).setItem(eq(EquipmentSlot.CHEST), any());
    }

    @Test
    @DisplayName("equipping the role it already has changes nothing")
    void theSameRoleAgainChangesNothing() {
        roles.equipRole(zombie, Role.KNIGHT);
        changes.clear();

        assertTrue(roles.equipRole(zombie, Role.KNIGHT, RoleChangeCause.EXTERNAL));

        assertTrue(changes.isEmpty());
    }

    @Test
    @DisplayName("a cancelled change keeps the old role and leaves the armor alone")
    void aCancelledChangeKeepsTheOldRole() {
        roles.equipRole(zombie, Role.KNIGHT);
        cancelChanges = true;

        assertFalse(roles.equipRole(zombie, Role.BRUTE));

        assertEquals(Optional.of(Role.KNIGHT), roles.getRole(zombie));
        verify(health, times(1)).setBaseHealth(eq(zombie), anyDouble());
        assertEquals(1, equipmentChanges(EquipmentSlot.HEAD), "only the knight's helmet was put on");
    }

    @Test
    @DisplayName("an entity no longer wearing a full set loses its role and its role's health")
    void anIncompleteSetClearsTheRole() {
        roles.equipRole(zombie, Role.ASSASSIN);
        when(armor.resolve(zombie)).thenReturn(null);

        roles.refreshRole(zombie, RoleChangeCause.EXTERNAL);

        assertTrue(roles.getRole(zombie).isEmpty());
        verify(health).resetBaseHealth(zombie);
        assertEquals(Role.ASSASSIN, changes.getLast().getPrevious());
    }

    @Test
    @DisplayName("an entity that is cleaned up holds no role")
    void cleaningUpForgetsTheEntity() {
        roles.equipRole(zombie, Role.MAGE);

        roles.cleanUp(zombie);

        assertFalse(roles.hasRole(zombie, Role.MAGE));
        assertFalse(roles.getLivingEntities().contains(zombie));
    }

    @Test
    @DisplayName("a player's role is saved as their last one and counted as an equip")
    void aPlayersRoleIsRemembered() {
        final Player player = mock(Player.class);
        when(player.getEquipment()).thenReturn(equipment);
        final Client client = clients.search().online(player);

        roles.equipRole(player, Role.RANGER);
        when(client.getGamer().getProperty(ChampionsProperty.CURRENT_ROLE)).thenReturn(Optional.of("ranger"));

        verify(client.getGamer()).saveProperty(ChampionsProperty.CURRENT_ROLE, "RANGER");
        verify(client.getStatContainer()).incrementStat(any(), eq(1L));
        assertEquals(Optional.of(Role.RANGER), roles.getLastEquippedRole(player));
    }
    private long equipmentChanges(EquipmentSlot slot) {
        return mockingDetails(equipment).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("setItem") && call.getArgument(0) == slot)
                .count();
    }
}
