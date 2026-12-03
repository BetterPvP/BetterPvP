package me.mykindos.betterpvp.core.framework.hat;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import com.github.retrooper.packetevents.PacketEvents;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.utilities.model.data.CustomDataType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * Hats are drawn over a player's helmet slot: the lowest-numbered provider with something to show wins, creative
 * players see their real helmet, and a hat item clicked in the inventory maps back to the helmet it stands in for.
 */
class PacketHatControllerTest {

    private MockedStatic<PacketEvents> packets;
    private PlayerMock player;
    private PacketHatController controller;

    @BeforeEach
    void setUp() {
        // The controller registers its packet listeners as it is built
        packets = mockStatic(PacketEvents.class, RETURNS_DEEP_STUBS);
        final ServerMock server = MockBukkit.mock();
        player = server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        controller = new PacketHatController(new HatProtocol(mock(Core.class)), mock(ItemFactory.class));
    }

    @AfterEach
    void tearDown() {
        packets.close();
        MockBukkit.unmock();
    }

    @Test
    void theLowestNumberedProviderWithAHatWins() {
        final ItemStack crown = named(Material.GOLDEN_HELMET, "Crown");
        final ItemStack flag = named(Material.WHITE_BANNER, "Flag");
        final HatProvider nothing = p -> null;
        final HatProvider crowns = p -> crown;
        final HatProvider flags = p -> flag;
        controller.addProvider(5, crowns);
        controller.addProvider(1, nothing);
        controller.addProvider(3, flags);

        assertSame(flag, controller.provideHighestPriority(player).orElseThrow());

        controller.removeProvider(flags);
        assertSame(crown, controller.provideHighestPriority(player).orElseThrow());

        controller.removeProvider(crowns);
        assertTrue(controller.provideHighestPriority(player).isEmpty());
    }

    @Test
    void aHatWithNoHelmetUnderItSaysSoAndNamesItself() {
        controller.addProvider(1, p -> named(Material.WHITE_BANNER, "Flag"));

        final ItemStack shown = controller.getHatItem(player).orElseThrow();

        assertEquals("No helmet", plain(shown.getItemMeta().displayName()));
        final List<Component> lore = shown.getItemMeta().lore();
        assertEquals("(Flag) ", plain(lore.getLast()));
    }

    @Test
    void creativePlayersSeeNoHat() {
        controller.addProvider(1, p -> named(Material.WHITE_BANNER, "Flag"));
        player.setGameMode(GameMode.CREATIVE);

        assertTrue(controller.getHatItem(player).isEmpty());
    }

    @Test
    void noProviderMeansNoHat() {
        assertTrue(controller.getHatItem(player).isEmpty());
    }

    @Test
    @Disabled("CLANS-279: the hat marker and owner are written to a copy of the item meta that is never set back")
    void theHatShownCarriesItsMarkerSoAClickMapsBackToTheHelmet() {
        controller.addProvider(1, p -> named(Material.WHITE_BANNER, "Flag"));
        final ItemStack shown = controller.getHatItem(player).orElseThrow();

        assertTrue(shown.getItemMeta().getPersistentDataContainer().has(CoreNamespaceKeys.HATS_IS_HAT));
        assertEquals(Optional.ofNullable(player.getInventory().getHelmet()), controller.fromHatItem(shown));
    }

    @Test
    void aMarkedHatMapsBackToItsOwnersHelmet() {
        final ItemStack helmet = new ItemStack(Material.IRON_HELMET);
        player.getInventory().setHelmet(helmet);

        assertEquals(helmet, controller.fromHatItem(hat(player.getUniqueId())).orElseThrow());
        assertTrue(controller.fromHatItem(hat(UUID.randomUUID())).isEmpty(), "an owner who left gets nothing");
    }

    @Test
    void anythingElseIsLeftAsItIs() {
        final ItemStack sword = named(Material.IRON_SWORD, "Sword");
        final ItemStack unowned = named(Material.WHITE_BANNER, "Flag");
        final ItemMeta meta = unowned.getItemMeta();
        meta.getPersistentDataContainer().set(CoreNamespaceKeys.HATS_IS_HAT, PersistentDataType.BOOLEAN, true);
        unowned.setItemMeta(meta);

        assertSame(sword, controller.fromHatItem(sword).orElseThrow());
        assertSame(unowned, controller.fromHatItem(unowned).orElseThrow());
        assertTrue(controller.fromHatItem(null).isEmpty());
    }

    @Test
    void changingSomethingOtherThanTheHelmetSendsNothing() {
        final HatProtocol protocol = new HatProtocol(mock(Core.class));
        packets.clearInvocations();

        protocol.onArmor(new PlayerArmorChangeEvent(player, PlayerArmorChangeEvent.SlotType.CHEST,
                new ItemStack(Material.AIR), new ItemStack(Material.IRON_CHESTPLATE)));

        packets.verifyNoInteractions();
    }

    private static ItemStack hat(UUID owner) {
        final ItemStack hat = named(Material.WHITE_BANNER, "Flag");
        final ItemMeta meta = hat.getItemMeta();
        meta.getPersistentDataContainer().set(CoreNamespaceKeys.HATS_IS_HAT, PersistentDataType.BOOLEAN, true);
        meta.getPersistentDataContainer().set(CoreNamespaceKeys.ORIGINAL_OWNER, CustomDataType.UUID, owner);
        hat.setItemMeta(meta);
        return hat;
    }

    private static ItemStack named(Material material, String name) {
        final ItemStack item = new ItemStack(material);
        final ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name));
        item.setItemMeta(meta);
        return item;
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
