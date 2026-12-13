package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.ClansComponent;
import me.mykindos.betterpvp.clans.ClansHarness;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.core.EnergyItem;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.components.clans.data.ClanTerritory;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** How a clan gains energy from shards and amethyst, and how long its energy lasts, through the real energy listener. */
class ClanEnergyFlowTest {

    private PluginHarness<Clans, ClansComponent> harness;
    private ClanManager manager;
    private WorldMock world;
    private PlayerMock member;
    private Clan clan;

    @BeforeEach
    void setUp() {
        // Energy shards are built as item views, which read default attribute modifiers
        MockBukkitGaps.fillDefaultAttributeModifiers();
        harness = ClansHarness.boot(ClanEnergyFeature.class);
        manager = harness.getComponent().clanManager();
        world = harness.getServer().addSimpleWorld("world");
        member = harness.join("Miner");
        member.setGameMode(GameMode.SURVIVAL);

        clan = new Clan(1L);
        clan.setName("Wolves");
        clan.getMembers().add(new ClanMember(member.getUniqueId(), ClanMember.MemberRank.LEADER, member.getName()));
        // As the clan's join listener marks a player online
        member.setMetadata("clan", new FixedMetadataValue(harness.getPlugin(), clan.getId()));
        manager.addObject(clan.getId(), clan);
        // A new clan starts with some energy, so each test reads what it gained
        clan.setEnergy(0);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void aMemberPickingUpAShardGivesItsEnergyToTheClan() {
        final Item shard = drop(EnergyItem.SHARD.generateItem(30, true));
        shard.getItemStack().setAmount(2);

        final EntityPickupItemEvent event = new EntityPickupItemEvent(member, shard, 0);
        event.callEvent();

        assertTrue(event.isCancelled(), "the shard goes to the clan, not the inventory");
        assertTrue(shard.isDead());
        assertEquals(60, clan.getEnergy());
    }

    @Test
    void aPlayerWithoutAClanKeepsTheShardToCashInLater() {
        final PlayerMock loner = harness.join("Loner");
        final Item shard = drop(EnergyItem.SHARD.generateItem(30, true));

        final EntityPickupItemEvent event = new EntityPickupItemEvent(loner, shard, 0);
        event.callEvent();

        assertFalse(event.isCancelled());
        assertEquals(0, clan.getEnergy());
    }

    @Test
    void onlyPlayersCanPickUpShards() {
        final Item shard = drop(EnergyItem.SHARD.generateItem(30, true));

        final EntityPickupItemEvent event = new EntityPickupItemEvent(mock(LivingEntity.class), shard, 0);
        event.callEvent();

        assertTrue(event.isCancelled());
        assertEquals(0, clan.getEnergy());
    }

    @Test
    void aShardThatIsNotAutoDepositedIsAnOrdinaryItem() {
        final Item shard = drop(EnergyItem.SHARD.generateItem(30, false));

        final EntityPickupItemEvent event = new EntityPickupItemEvent(member, shard, 0);
        event.callEvent();

        assertFalse(event.isCancelled());
        assertEquals(0, clan.getEnergy());
    }

    @Test
    void aHopperCannotTakeAnAutoDepositShard() {
        final InventoryPickupItemEvent shard = new InventoryPickupItemEvent(mock(Inventory.class),
                drop(EnergyItem.SHARD.generateItem(30, true)));
        final InventoryPickupItemEvent stone = new InventoryPickupItemEvent(mock(Inventory.class),
                drop(new ItemStack(Material.STONE)));
        shard.callEvent();
        stone.callEvent();

        assertTrue(shard.isCancelled());
        assertFalse(stone.isCancelled());
    }

    @Test
    void energyLastsLongerForAClanWithLessLand() {
        clan.setEnergy(150);
        assertEquals(6 * 3_600_000L, clan.getEnergyDuration(), "no land drains as one claim, 25 an hour");

        for (int x = 0; x < 3; x++) {
            clan.getTerritory().add(new ClanTerritory("world_" + x + "_0"));
        }
        assertEquals(2 * 3_600_000L, clan.getEnergyDuration(), "three claims drain 75 an hour");
    }

    @Test
    void energyIsCappedAtOneHundredThousand() {
        clan.setEnergy(99_990);
        clan.grantEnergy(member, 50, "Test");

        assertEquals(100_000, clan.getEnergy());
    }

    @Test
    void anAmethystClusterOutsideTheFieldsDropsAShardWorthTheTopThirdOfTheRange() {
        // The default range is 25 to 50 energy
        final Block block = world.getBlockAt(0, 10, 0);
        block.setType(Material.AMETHYST_CLUSTER);

        member.simulateBlockBreak(block);
        harness.tick();

        final List<Integer> energies = world.getEntities().stream()
                .filter(Item.class::isInstance).map(Item.class::cast)
                .map(item -> EnergyItem.getEnergyAmount(item.getItemStack(), true))
                .filter(OptionalInt::isPresent).map(OptionalInt::getAsInt)
                // A broken block can also drop a two-energy shard by chance
                .filter(energy -> energy != 2)
                .toList();
        assertEquals(1, energies.size(), "one shard from the cluster: " + energies);
        assertTrue(energies.getFirst() >= 25 + 2 * 25 / 3 && energies.getFirst() < 50, "worth " + energies.getFirst());
    }

    private Item drop(ItemStack stack) {
        return world.dropItem(new Location(world, 0, 10, 0), stack);
    }
}
