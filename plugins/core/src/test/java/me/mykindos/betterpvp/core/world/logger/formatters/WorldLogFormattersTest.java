package me.mykindos.betterpvp.core.world.logger.formatters;

import me.mykindos.betterpvp.core.world.logger.WorldLog;
import me.mykindos.betterpvp.core.world.logger.WorldLogAction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.inventory.ItemFactoryMock;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Each logged item movement reads as one line naming who or what moved how many of which item, and where. A log
 * without its item falls back to one of the logged material.
 */
@DisplayName("A world log line for an item")
class WorldLogFormattersTest {

    /** MockBukkit can't turn an item into a hover, so this server's item factory shows the item's type and count. */
    static final class HoverServer extends ServerMock {
        private final ItemFactoryMock items = new ItemFactoryMock() {
            @Override
            public @NotNull HoverEvent<HoverEvent.ShowItem> asHoverEvent(@NotNull ItemStack item,
                                                                        @NotNull UnaryOperator<HoverEvent.ShowItem> op) {
                return HoverEvent.showItem(op.apply(HoverEvent.ShowItem.showItem(item.getType().getKey(), item.getAmount())));
            }
        };

        @Override
        public @NotNull ItemFactory getItemFactory() {
            return items;
        }
    }

    @BeforeEach
    void setUp() {
        MockBukkit.mock(new HoverServer());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static WorldLog log(String material, ItemStack item, Map<String, String> metadata) {
        return WorldLog.builder().world("world").blockX(1).blockY(64).blockZ(1).action(WorldLogAction.BLOCK_MOVE_ITEM)
                .material(material).itemStack(item).metadata(new HashMap<>(metadata)).time(Instant.now()).build();
    }

    private static String line(WorldLogFormatter formatter, WorldLog log) {
        return PlainTextComponentSerializer.plainText().serialize(formatter.getPrefix().append(formatter.format(log)));
    }

    private static ItemStack named(Material material, int amount, String name) {
        final ItemStack item = new ItemStack(material, amount);
        final ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name));
        item.setItemMeta(meta);
        return item;
    }

    @Test
    @DisplayName("a deposit or withdrawal names the player, the item and the container")
    void containers() {
        final WorldLog withItem = log("CHEST", named(Material.DIAMOND, 3, "Gem"), Map.of("PlayerName", "Steve"));
        final WorldLog noItem = log("BARREL", null, Map.of());

        assertEquals(" + Steve deposited 3x Gem into chest", line(new ContainerDepositItemWorldLogFormatter(), withItem));
        assertEquals(" + UNKNOWN deposited 1x BARREL into barrel", line(new ContainerDepositItemWorldLogFormatter(), noItem));
        assertEquals(" - Steve withdrew 3x Gem from chest", line(new ContainerWithdrawItemWorldLogFormatter(), withItem));
        assertEquals(" - UNKNOWN withdrew 1x BARREL from barrel", line(new ContainerWithdrawItemWorldLogFormatter(), noItem));

        final HoverEvent<?> hover = new ContainerDepositItemWorldLogFormatter().format(withItem).children().get(1).hoverEvent();
        final HoverEvent.ShowItem shown = (HoverEvent.ShowItem) hover.value();
        assertEquals(Material.DIAMOND.getKey(), shown.item());
        assertEquals(3, shown.count());
    }

    @Test
    @DisplayName("an entity's drop or pickup names the player, else the entity, else no one")
    void entities() {
        final ItemStack bread = new ItemStack(Material.BREAD, 2);
        final EntityDropItemWorldLogFormatter drop = new EntityDropItemWorldLogFormatter();
        final EntityPickupItemWorldLogFormatter pickup = new EntityPickupItemWorldLogFormatter();

        assertEquals(" - Steve dropped 2x BREAD",
                line(drop, log("BREAD", bread, Map.of("PlayerName", "Steve", "EntityName", "Zombie"))));
        assertEquals(" - Zombie dropped 2x BREAD", line(drop, log("BREAD", bread, Map.of("EntityName", "Zombie"))));
        assertEquals(" - UNKNOWN dropped 1x APPLE", line(drop, log("APPLE", null, Map.of())));

        assertEquals(" + Steve picked up 2x BREAD", line(pickup, log("BREAD", bread, Map.of("PlayerName", "Steve"))));
        assertEquals(" + Zombie picked up 2x BREAD", line(pickup, log("BREAD", bread, Map.of("EntityName", "Zombie"))));
        assertEquals(" + UNKNOWN picked up 1x APPLE", line(pickup, log("APPLE", null, Map.of())));
    }

    @Test
    @DisplayName("a hopper's move or a dispenser's shot names the source in lower case, or unknown")
    void sources() {
        final ItemStack arrows = new ItemStack(Material.ARROW, 16);

        assertEquals(" + hopper added 16x ARROW to chest",
                line(new InventoryMoveWorldLogFormatter(), log("CHEST", arrows, Map.of("Source", "HOPPER"))));
        assertEquals(" + unknown added 1x CHEST to chest",
                line(new InventoryMoveWorldLogFormatter(), log("CHEST", null, Map.of())));
        assertEquals(" - dispenser dispensed 16x ARROW",
                line(new ItemDispensedWorldLogFormatter(), log("ARROW", arrows, Map.of("Source", "DISPENSER"))));
        assertEquals(" - unknown dispensed 1x ARROW",
                line(new ItemDispensedWorldLogFormatter(), log("ARROW", null, Map.of())));
    }

    @Test
    @DisplayName("blocks that drop, pick up or are blown up name the block, and despawns name the item")
    void blocks() {
        final ItemStack seeds = new ItemStack(Material.WHEAT_SEEDS, 4);

        assertEquals(" - wheat dropped 4x WHEAT_SEEDS",
                line(new BlockDropItemWorldLogFormatter(), log("WHEAT", seeds, Map.of())));
        assertEquals(" - stone dropped 1x STONE", line(new BlockDropItemWorldLogFormatter(), log("STONE", null, Map.of())));
        assertEquals(" + hopper picked up 4x WHEAT_SEEDS",
                line(new InventoryPickupWorldLogFormatter(), log("HOPPER", seeds, Map.of())));
        assertEquals(" + hopper picked up 1x HOPPER", line(new InventoryPickupWorldLogFormatter(), log("HOPPER", null, Map.of())));
        assertEquals(" - creeper destroyed stone",
                line(new BlockExplodeWorldLogFormatter(), log("STONE", null, Map.of("Source", "CREEPER"))));
        assertEquals(" - unknown destroyed stone", line(new BlockExplodeWorldLogFormatter(), log("STONE", null, Map.of())));
        assertEquals(" - 4x WHEAT_SEEDS despawned ",
                line(new ItemDespawnWorldLogFormatter(), log("WHEAT_SEEDS", seeds, Map.of())));
        assertEquals(" - 1x STICK despawned ", line(new ItemDespawnWorldLogFormatter(), log("STICK", null, Map.of())));
    }

    @Test
    @DisplayName("a despawn is logged under the action its formatter reads")
    void despawnActionMatches() {
        assertEquals(new ItemDespawnWorldLogFormatter().requiredAction(), WorldLogAction.ITEM_DESPAWN.name());
    }

    @Test
    @DisplayName("a despawn saved under the old misspelt action reads back as a despawn")
    void misspeltDespawnReadsBack() {
        assertEquals(WorldLogAction.ITEM_DESPAWN, WorldLogAction.fromStored("ITEM_DEPSAWN"));
        assertEquals(WorldLogAction.BLOCK_PLACE, WorldLogAction.fromStored("BLOCK_PLACE"));
    }
}
