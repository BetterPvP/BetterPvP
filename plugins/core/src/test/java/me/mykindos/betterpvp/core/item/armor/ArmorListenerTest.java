package me.mykindos.betterpvp.core.item.armor;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.block.SmartBlockFactory;
import me.mykindos.betterpvp.core.item.armor.ArmorEvent.ArmorAction;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

// MockBukkit can't tell which slot a material equips to, or convert inventory view slots, so of the ways to change
// armour only dying can be driven in a unit test.
@DisplayName("Dying is announced as taking off each worn piece of armour")
class ArmorListenerTest {

    private ServerMock server;
    private PlayerMock player;
    private final List<ArmorEvent> heard = new ArrayList<>();

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final Plugin plugin = MockBukkit.createMockPlugin();
        player = server.addPlayer();
        server.getPluginManager().registerEvents(new ArmorListener(mock(Core.class), mock(SmartBlockFactory.class)),
                plugin);
        server.getPluginManager().registerEvent(ArmorUnequipEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> heard.add((ArmorEvent) event), plugin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("each worn piece comes off in its own slot, and nothing comes off when the inventory is kept")
    void dyingUnequipsEachPiece() {
        player.getInventory().setHelmet(new ItemStack(Material.IRON_HELMET));
        player.getInventory().setBoots(new ItemStack(Material.IRON_BOOTS));

        final PlayerDeathEvent kept = death();
        kept.setKeepInventory(true);
        server.getPluginManager().callEvent(kept);
        assertTrue(heard.isEmpty());

        server.getPluginManager().callEvent(death());
        final List<EquipmentSlot> slots = heard.stream().map(ArmorEvent::getArmorSlot).toList();
        assertTrue(slots.containsAll(List.of(EquipmentSlot.HEAD, EquipmentSlot.FEET)), slots.toString());
        assertTrue(heard.stream().allMatch(event -> event.getAction() == ArmorAction.DEATH));
        assertEquals(Material.IRON_HELMET, heard.stream().filter(event -> event.getArmorSlot() == EquipmentSlot.HEAD)
                .findFirst().orElseThrow().getItem().getType());
    }

    private PlayerDeathEvent death() {
        return new PlayerDeathEvent(player, DamageSource.builder(DamageType.GENERIC).build(), new ArrayList<>(), 0,
                (String) null);
    }
}
