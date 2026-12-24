package me.mykindos.betterpvp.clans.world.camp.settler.recruit;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.recruit.SettlerOdds;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecruitConfigTest {

    private static final Map<SettlerKind, Double> EVEN = Map.of(SettlerKind.WORKER, 50.0, SettlerKind.RESIDENT, 50.0);

    private static RecruitConfig load(String yaml) throws Exception {
        final ExtendedYamlConfiguration settlers = new ExtendedYamlConfiguration();
        settlers.loadFromString(yaml);
        final Clans clans = mock(Clans.class);
        when(clans.getConfig("settlers")).thenReturn(settlers);
        return new RecruitConfig(clans);
    }

    private static String shipped() throws IOException {
        try (InputStream in = RecruitConfigTest.class.getClassLoader().getResourceAsStream("configs/settlers.yml")) {
            return new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void boatsBringTheSpecsOddsAndPrices() throws Exception {
        final RecruitConfig config = load(shipped());

        assertEquals(new SettlerOdds(Map.of(SettlerRarity.COMMON, 70.0, SettlerRarity.UNCOMMON, 22.0,
                SettlerRarity.RARE, 7.0, SettlerRarity.LEGENDARY, 1.0), EVEN), config.getArrivalOdds());
        assertEquals(Map.of(SettlerRarity.COMMON, 0L, SettlerRarity.UNCOMMON, 4_500L, SettlerRarity.RARE, 15_000L,
                SettlerRarity.LEGENDARY, 60_000L), config.getArrivalPrices());
    }

    @Test
    void theHiringBoardHasTheSpecsOddsAndPrices() throws Exception {
        final RecruitConfig config = load(shipped());

        assertEquals(new SettlerOdds(Map.of(SettlerRarity.COMMON, 60.0, SettlerRarity.UNCOMMON, 28.0,
                SettlerRarity.RARE, 10.0, SettlerRarity.LEGENDARY, 2.0), EVEN), config.getBoardOdds());
        assertEquals(Map.of(SettlerRarity.COMMON, 5_000L, SettlerRarity.UNCOMMON, 15_000L, SettlerRarity.RARE, 50_000L,
                SettlerRarity.LEGENDARY, 200_000L), config.getBoardPrices());
        assertEquals(4, config.getBoardSize());
        assertEquals(Duration.ofHours(12), config.getBoardRefresh());
        assertEquals(2_000, config.getReroll());
    }

    @Test
    void milestonesSendTheSpecsSettlers() throws Exception {
        assertEquals(Map.of(
                5, new RecruitConfig.Milestone(SettlerKind.WORKER, SettlerRarity.UNCOMMON),
                10, new RecruitConfig.Milestone(SettlerKind.WORKER, SettlerRarity.RARE),
                25, new RecruitConfig.Milestone(SettlerKind.RESIDENT, SettlerRarity.RARE),
                50, new RecruitConfig.Milestone(null, SettlerRarity.LEGENDARY),
                100, new RecruitConfig.Milestone(SettlerKind.WORKER, SettlerRarity.LEGENDARY)),
                load(shipped()).getMilestones());
    }

    @Test
    void aMilestoneWithAnUnknownKindIsSkipped() throws Exception {
        final RecruitConfig config = load("""
                milestones:
                  5: {kind: ghost, rarity: common}
                  10: {kind: resident, rarity: rare}
                """);

        assertEquals(Map.of(10, new RecruitConfig.Milestone(SettlerKind.RESIDENT, SettlerRarity.RARE)),
                config.getMilestones());
    }
}
