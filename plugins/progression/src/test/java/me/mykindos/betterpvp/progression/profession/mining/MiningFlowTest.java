package me.mykindos.betterpvp.progression.profession.mining;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import org.bukkit.Material;
import org.jooq.Record2;
import org.bukkit.block.Block;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_MINING_DAILY;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Breaking an ore reaches the mining handler and the player's mining experience. */
class MiningFlowTest {

    private PluginHarness<Progression, ProgressionComponent> harness;
    private MiningHandler mining;
    private PlayerMock player;
    private Block block;

    @BeforeEach
    void setUp() {
        harness = ProgressionHarness.boot(MiningFeature.class);
        harness.getPlugin().getConfig().set("mining.xpPerBlock.diamond_ore", 40);
        mining = harness.getComponent().miningHandler();
        mining.loadConfig();

        final WorldMock world = harness.getServer().addSimpleWorld("mine");
        player = harness.join("Miner");
        harness.await(() -> mining.getProfessionData(player.getUniqueId()) != null);
        block = world.getBlockAt(0, 10, 0);
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void miningAnOreGrantsItsExperience() {
        block.setType(Material.DIAMOND_ORE);

        player.simulateBlockBreak(block);
        harness.tick();

        assertEquals(40, experience());
        assertEquals(Map.of(Material.DIAMOND_ORE.name(), 1L), minedToday());
    }

    @Test
    void miningPlainDirtGrantsNothing() {
        block.setType(Material.DIRT);

        player.simulateBlockBreak(block);
        harness.tick();

        assertEquals(0, experience());
        assertEquals(Map.of(), minedToday());
    }

    private Map<String, Long> minedToday() {
        mining.getMiningRepository().saveMinedBlocks(false);
        final var d = PROGRESSION_MINING_DAILY;
        return harness.getDatabase().getDslContext().select(d.MATERIAL, d.AMOUNT).from(d)
                .where(d.DAY.eq(LocalDate.now(ZoneOffset.UTC)))
                .fetchMap(Record2::value1, Record2::value2);
    }

    private double experience() {
        return mining.getProfessionData(player.getUniqueId()).getExperience();
    }

}
