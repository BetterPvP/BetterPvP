package me.mykindos.betterpvp.clans.world.camp.upgrade;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.settler.menu.MenuProbe;
import me.mykindos.betterpvp.clans.world.camp.storage.CampChest;
import me.mykindos.betterpvp.clans.world.camp.storage.StorehouseChests;
import me.mykindos.betterpvp.clans.world.camp.structure.CampStructures;
import me.mykindos.betterpvp.clans.world.camp.structure.CampUpgrades;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.world.construction.ConstructionSite;
import me.mykindos.betterpvp.core.world.construction.Holding;
import me.mykindos.betterpvp.core.world.construction.Worksite;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The Sorting Table files a member's main inventory into the camp's chests in one go, leaving the hotbar alone, and
 * says what it moved and what didn't fit.
 */
class SortingTableTest {

    private static final SiteKey CAMP = Camps.keyFor(7);

    private PluginHarness<Clans, ClansComponent> harness;
    private final CampUpgrades upgrades = mock(CampUpgrades.class);
    private final StorehouseChests chests = mock(StorehouseChests.class);
    private final ClanManager clanManager = mock(ClanManager.class);
    private final CampChest chest = mock(CampChest.class);
    private SortingTable table;
    private PlayerMock member;
    private Inventory storage;

    @BeforeEach
    void setUp() {
        harness = ClansHarness.boot();
        member = harness.join("Member");
        table = MenuProbe.build(SortingTable.class, upgrades, chests, clanManager);
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(7L);
        when(clanManager.getClanByPlayer(member)).thenReturn(Optional.of(clan));
        when(upgrades.has(CAMP, CampStructures.STOREHOUSE, SortingTable.ID)).thenReturn(true);
        final Holding holding = new Holding();
        final Worksite worksite = new Worksite(CAMP, mock(ConstructionSite.class), holding, member.getWorld());
        when(chests.here(member, CAMP)).thenReturn(Optional.of(worksite));
        when(chests.chests(holding, member.getWorld())).thenReturn(List.of(chest));
        storage = harness.getServer().createInventory(null, 27);
        when(chests.inventory(member.getWorld(), chest)).thenReturn(Optional.of(storage));
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void theMainInventoryIsFiledIntoTheChestsAndTheHotbarStays() {
        storage.setItem(0, new ItemStack(Material.COBBLESTONE, 5));
        member.getInventory().setItem(0, new ItemStack(Material.DIAMOND_SWORD));
        member.getInventory().setItem(9, new ItemStack(Material.COBBLESTONE, 64));
        member.getInventory().setItem(20, new ItemStack(Material.DIRT, 10));

        table.sort(member, CAMP);

        assertEquals(69, count(storage, Material.COBBLESTONE));
        assertEquals(10, count(storage, Material.DIRT));
        assertNull(member.getInventory().getItem(9));
        assertNull(member.getInventory().getItem(20));
        assertEquals(Material.DIAMOND_SWORD, member.getInventory().getItem(0).getType());
        verify(chests).save(member.getWorld(), chest);
        assertEquals(List.of("clans.camp.upgrade.sorting_table.done"), keys());
    }

    @Test
    void whatDoesNotFitStaysAndIsCounted() {
        for (int slot = 0; slot < storage.getSize() - 1; slot++) {
            storage.setItem(slot, new ItemStack(Material.STONE, 64));
        }
        member.getInventory().setItem(9, new ItemStack(Material.DIRT, 64));
        member.getInventory().setItem(10, new ItemStack(Material.DIRT, 30));

        table.sort(member, CAMP);

        assertEquals(64, count(storage, Material.DIRT));
        assertEquals(30, count(member.getInventory(), Material.DIRT));
        assertEquals(List.of("clans.camp.upgrade.sorting_table.done", "clans.camp.upgrade.sorting_table.left"), keys());
    }

    @Test
    void aFullCampSaysSoAndMovesNothing() {
        for (int slot = 0; slot < storage.getSize(); slot++) {
            storage.setItem(slot, new ItemStack(Material.STONE, 64));
        }
        member.getInventory().setItem(9, new ItemStack(Material.DIRT, 10));

        table.sort(member, CAMP);

        assertEquals(10, count(member.getInventory(), Material.DIRT));
        verify(chests, never()).save(any(), any());
        assertEquals(List.of("clans.camp.upgrade.sorting_table.full"), keys());
    }

    @Test
    void sortingIsRefusedWithItsReason() {
        table.sort(member, CAMP);
        assertEquals(List.of("clans.camp.upgrade.sorting_table.nothing"), keys(), "An empty inventory");

        when(chests.inventory(member.getWorld(), chest)).thenReturn(Optional.empty());
        table.sort(member, CAMP);
        assertEquals(List.of("clans.camp.storage.no_chests"), keys());

        when(chests.here(member, CAMP)).thenReturn(Optional.empty());
        table.sort(member, CAMP);
        assertEquals(List.of("clans.camp.storage.not_here"), keys());

        when(upgrades.has(CAMP, CampStructures.STOREHOUSE, SortingTable.ID)).thenReturn(false);
        table.sort(member, CAMP);
        assertEquals(List.of("clans.camp.upgrade.sorting_table.inactive"), keys());

        when(clanManager.getClanByPlayer(member)).thenReturn(Optional.empty());
        table.sort(member, CAMP);
        assertEquals(List.of("clans.camp.hall.members_only"), keys());
    }

    private static int count(Inventory inventory, Material material) {
        int total = 0;
        for (ItemStack stack : inventory.getContents()) {
            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    /** The translation keys of what the member was told since last asked. */
    private List<String> keys() {
        final List<String> keys = new ArrayList<>();
        Component next;
        while ((next = member.nextComponentMessage()) != null) {
            if (next instanceof TranslatableComponent translatable) {
                keys.add(translatable.key());
            }
        }
        assertTrue(keys.size() <= 2, keys.toString());
        return keys;
    }

}
