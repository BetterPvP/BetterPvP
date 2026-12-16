package me.mykindos.betterpvp.progression.profession.fishing;

import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.loot.LootContext;
import me.mykindos.betterpvp.core.loot.LootSource;
import me.mykindos.betterpvp.core.loot.ReplacementStrategy;
import me.mykindos.betterpvp.core.loot.event.LootAwardedEvent;
import me.mykindos.betterpvp.core.loot.session.LootSession;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import me.mykindos.betterpvp.progression.profession.fishing.loot.FishLoot;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A fish caught from the fishing loot reaches the fishing handler, the player's experience and the database. */
class FishingFlowTest {

    private PluginHarness<Progression, ProgressionComponent> harness;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        harness = ProgressionHarness.boot(FishingFeature.class);
        harness.getServer().addSimpleWorld("lake");
        player = harness.join("Angler");
        harness.await(() -> harness.getComponent().fishingHandler().getProfessionData(player.getUniqueId()) != null);
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    void aCaughtFishGrantsExperienceByWeightAndIsStored() {
        final FishingHandler fishing = harness.getComponent().fishingHandler();
        final FishLoot loot = new FishLoot(harness.getPlugin(), fishing.getItemFactory(), new NamespacedKey("progression", "trout"), "Trout",
                20, 20, ReplacementStrategy.UNSET, context -> true);
        final LootContext context = new LootContext(LootSession.newSession(List.of(), player), player.getLocation(),
                LootSource.of("Fishing", "fishing:catch"));

        new LootAwardedEvent(null, context, loot, null).callEvent();
        harness.tick();

        assertEquals(20 * fishing.getConfig().get().getXpPerPound(),
                fishing.getProfessionData(player.getUniqueId()).getExperience(), 1e-9);

        // Caught fish are summed per player-day and written in batches, the last one as the feature shuts down
        harness.getFeatures().disable();
        assertEquals(1L, harness.getDatabase().getDslContext()
                .fetchValue("SELECT SUM(fish_count)::bigint FROM progression_fishing_daily"));
    }

}
