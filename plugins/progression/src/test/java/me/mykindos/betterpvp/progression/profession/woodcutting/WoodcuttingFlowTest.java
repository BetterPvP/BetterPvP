package me.mykindos.betterpvp.progression.profession.woodcutting;

import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.loot.LootBundle;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import me.mykindos.betterpvp.progression.profile.ProfessionData;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Chopping a log reaches the woodcutting handler, the player's experience and their level. */
class WoodcuttingFlowTest {

    private PluginHarness<Progression, ProgressionComponent> harness;
    private WoodcuttingHandler woodcutting;
    private PlayerMock player;
    private WorldMock world;

    @BeforeEach
    void setUp() {
        // The woodcutting items build item views, which read default attribute modifiers
        MockBukkitGaps.fillDefaultAttributeModifiers();
        harness = ProgressionHarness.boot(WoodcuttingFeature.class);
        // A chopped log's drops come from its loot table, which here drops nothing
        final LootTable noDrops = mock(LootTable.class);
        when(noDrops.generateLoot(any())).thenReturn(mock(LootBundle.class));
        when(harness.getServices().lootTableRegistry().loadLootTable(anyString())).thenReturn(noDrops);

        harness.getPlugin().getConfig().set("woodcutting.experiencePerWood.OAK_LOG", 10);
        harness.getPlugin().getConfig().set("woodcutting.experiencePerWood.MANGROVE_LOG", 15);
        harness.getPlugin().getConfig().set("woodcutting.experiencePerWood.BIRCH_LOG", 0);
        harness.getPlugin().getConfig().set("woodcutting.skillPointInterval", 2);
        woodcutting = harness.getComponent().woodcuttingHandler();
        woodcutting.loadConfig();
        woodcutting.reload();

        world = harness.getServer().addSimpleWorld("forest");
        player = harness.join("Lumberjack");
        harness.await(() -> woodcutting.getProfessionData(player.getUniqueId()) != null);
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void choppingALogGrantsItsExperience() {
        chop(Material.OAK_LOG, 0);
        chop(Material.MANGROVE_LOG, 1);

        assertEquals(25, data().getExperience(), 1e-9);
    }

    @Test
    void choppingCountsTheLogsChopped() {
        chop(Material.OAK_LOG, 0);
        chop(Material.OAK_LOG, 1);

        assertEquals(2L, data().getProperties().get("TOTAL_LOGS_CHOPPED"));
    }

    @Test
    void aBlockWithNoExperienceGrantsNothing() {
        chop(Material.BIRCH_LOG, 0);
        chop(Material.STONE, 1);

        assertEquals(0, data().getExperience());
        assertNull(data().getProperties().get("TOTAL_LOGS_CHOPPED"));
    }

    @Test
    void aLogAPlayerPlacedGrantsNothing() {
        final Block block = world.getBlockAt(0, 10, 0);
        when(harness.getServices().blockTagManager().isPlayerPlaced(block)).thenReturn(true);

        chop(Material.OAK_LOG, 0);

        assertEquals(0, data().getExperience());
        assertNull(data().getProperties().get("TOTAL_LOGS_CHOPPED"));
    }

    @Test
    void enoughChoppingRaisesTheLevelAndItsSkillPoints() {
        for (int i = 0; i < 17; i++) {
            chop(Material.OAK_LOG, i);
        }

        // 170 experience passes level 3, which starts at 168.32
        assertEquals(3, data().getLevelFromExperience(data().getExperience()));
        // One skill point for every two levels
        assertEquals(1, woodcutting.getAvailableSkillPoints(data()));
    }

    private void chop(Material type, int x) {
        final Block block = world.getBlockAt(x, 10, 0);
        block.setType(type);
        player.simulateBlockBreak(block);
        harness.tick();
    }

    private ProfessionData data() {
        return woodcutting.getProfessionData(player.getUniqueId());
    }
}
