package me.mykindos.betterpvp.progression.commands;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import me.mykindos.betterpvp.progression.profession.fishing.FishingHandler;
import me.mykindos.betterpvp.progression.profession.mining.MiningFeature;
import me.mykindos.betterpvp.progression.profession.mining.MiningHandler;
import me.mykindos.betterpvp.progression.profession.skill.ProfessionNodeManager;
import me.mykindos.betterpvp.progression.profession.woodcutting.WoodcuttingHandler;
import me.mykindos.betterpvp.progression.profile.ProfessionProfile;
import me.mykindos.betterpvp.progression.profile.ProfessionProfileManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Set;

import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_EXP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Reloading Progression keeps the experience players gained since their progress was last written. */
class ProgressionReloadCommandTest {

    private PluginHarness<Progression, ProgressionComponent> harness;
    private MiningHandler mining;
    private ProfessionProfileManager profiles;
    private PlayerMock player;
    private Block block;

    @BeforeEach
    void setUp() {
        harness = ProgressionHarness.boot(MiningFeature.class);
        harness.getPlugin().getConfig().set("mining.xpPerBlock.diamond_ore", 40);
        mining = harness.getComponent().miningHandler();
        mining.loadConfig();
        profiles = harness.getComponent().professionProfileManager();

        block = harness.getServer().addSimpleWorld("mine").getBlockAt(0, 10, 0);
        player = harness.join("Miner");
        harness.await(() -> mining.getProfessionData(player.getUniqueId()) != null);
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void experienceGainedBeforeAReloadIsNotLost() {
        mine();
        final ProfessionProfile before = profiles.getObject(player.getUniqueId().toString()).orElseThrow();

        // The harness's client manager answers searches only, so it is told who is online here
        when(harness.getClientManager().getOnline()).thenReturn(Set.of(harness.client(player)));
        // Config reloads are stubbed: only the profile reload is under test
        new ProgressionCommand.ReloadCommand(mock(Progression.class), mock(ProfessionNodeManager.class),
                mock(FishingHandler.class), mock(MiningHandler.class), mock(WoodcuttingHandler.class), profiles,
                harness.getClientManager()).execute(mock(CommandSender.class), new String[0]);
        harness.await(() -> profiles.getObject(player.getUniqueId().toString())
                .filter(profile -> profile != before && profile.isLoaded()).isPresent());

        mine();
        assertEquals(80, mining.getProfessionData(player.getUniqueId()).getExperience());

        profiles.getRepository().processStatUpdates().join();
        profiles.getRepository().afterFlush(player.getUniqueId()).join();
        assertEquals(80L, storedExperience());
    }

    private void mine() {
        block.setType(Material.DIAMOND_ORE);
        player.simulateBlockBreak(block);
        harness.tick();
    }

    private long storedExperience() {
        return harness.getDatabase().getDslContext()
                .select(PROGRESSION_EXP.EXPERIENCE)
                .from(PROGRESSION_EXP)
                .where(PROGRESSION_EXP.CLIENT.eq(harness.client(player).getId()))
                .and(PROGRESSION_EXP.PROFESSION.eq("Mining"))
                .fetchOne(PROGRESSION_EXP.EXPERIENCE);
    }
}
