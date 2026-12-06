package me.mykindos.betterpvp.progression.profession.mining;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import me.mykindos.betterpvp.progression.profession.mining.repository.MiningRepository;
import org.bukkit.Material;
import org.jooq.DSLContext;
import org.jooq.Record2;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_MINING_DAILY;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Mined blocks are kept as one row per player, UTC day and block, and the board sums this season's ores over its window. */
class MiningDailyTotalsTest {

    private static final Set<Material> ORES = Set.of(Material.DIAMOND_ORE, Material.IRON_ORE);

    private PluginHarness<Progression, ProgressionComponent> harness;
    private MiningRepository repository;
    private DSLContext ctx;
    private int season;

    @BeforeEach
    void setUp() {
        harness = ProgressionHarness.boot(MiningFeature.class);
        repository = harness.getComponent().miningHandler().getMiningRepository();
        ctx = harness.getDatabase().getDslContext();
        season = Core.getCurrentRealm().getSeason().getId();
    }

    @AfterEach
    void tearDown() {
        if (harness != null) {
            harness.close();
        }
    }

    @Test
    @DisplayName("Blocks mined on one day flush as one row per block, and one after UTC midnight starts the next day")
    void blocksAreSummedPerUtcDayAndBlock() {
        final Client client = harness.client(harness.join("Miner"));
        final Instant midnight = Instant.parse("2026-12-06T00:00:00Z");
        for (int i = 1; i <= 5; i++) {
            repository.saveMinedBlock(client, Material.DIAMOND_ORE, midnight.minusSeconds(60L * i));
        }
        for (int i = 1; i <= 3; i++) {
            repository.saveMinedBlock(client, Material.IRON_ORE, midnight.minusSeconds(30L * i));
        }
        assertEquals(2, repository.saveMinedBlocks(false));
        assertEquals(Map.of(Material.DIAMOND_ORE.name(), 5L, Material.IRON_ORE.name(), 3L), day(client, LocalDate.parse("2026-12-05")));

        repository.saveMinedBlock(client, Material.DIAMOND_ORE, midnight.minusSeconds(1));
        repository.saveMinedBlock(client, Material.DIAMOND_ORE, midnight);
        assertEquals(2, repository.saveMinedBlocks(false));
        assertEquals(Map.of(Material.DIAMOND_ORE.name(), 6L, Material.IRON_ORE.name(), 3L), day(client, LocalDate.parse("2026-12-05")));
        assertEquals(Map.of(Material.DIAMOND_ORE.name(), 1L), day(client, LocalDate.parse("2026-12-06")));
        assertEquals(0, repository.saveMinedBlocks(false));
    }

    @ParameterizedTest
    @EnumSource(TemporalSort.class)
    @DisplayName("The board returns the top ten of its calendar window, counting this season's ores only")
    void theBoardSumsItsWindowThisSeason(TemporalSort window) {
        final LocalDate today = LocalDate.now(ZoneOffset.UTC);
        final List<LocalDate> days = List.of(today, TemporalSort.WEEKLY.firstDay(today), today.withDayOfMonth(1),
                today.withDayOfMonth(1).minusDays(1), today.minusDays(40)).stream().distinct().toList();
        final LocalDate first = window.firstDay(today);
        final Map<UUID, Long> expected = new HashMap<>();
        final var d = PROGRESSION_MINING_DAILY;
        for (int i = 0; i < 12; i++) {
            final UUID player = UUID.randomUUID();
            ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", 3000L + i, player.toString(), "Miner" + i);
            for (int j = 0; j < days.size(); j++) {
                // Unique per player in every window, so the tenth and eleventh never tie
                final long diamonds = ((i * 31L + j * 17) % 23 + 1) * 1000 + i * 7 + j;
                final long iron = 100L + i;
                ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.MATERIAL, d.AMOUNT)
                        .values(3000L + i, season, days.get(j), Material.DIAMOND_ORE.name(), diamonds)
                        .values(3000L + i, season, days.get(j), Material.IRON_ORE.name(), iron)
                        // Stone isn't one of the board's ores, and would top it if it counted
                        .values(3000L + i, season, days.get(j), Material.STONE.name(), 1_000_000L * (12 - i))
                        .execute();
                if (first == null || !days.get(j).isBefore(first)) {
                    expected.merge(player, diamonds + iron, Long::sum);
                }
            }
            // Another season's ores would top every board if they counted
            ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.MATERIAL, d.AMOUNT)
                    .values(3000L + i, season + 1, today, Material.DIAMOND_ORE.name(), 1_000_000L * (12 - i)).execute();
        }

        assertEquals(expected.entrySet().stream()
                        .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                        .limit(10)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)),
                repository.getTopOresMined(ORES, window).join());
        expected.forEach((player, ores) -> assertEquals(ores, repository.getOresMined(player, ORES, window).join()));
    }

    private Map<String, Long> day(Client client, LocalDate day) {
        final var d = PROGRESSION_MINING_DAILY;
        return ctx.select(d.MATERIAL, d.AMOUNT).from(d)
                .where(d.CLIENT.eq(client.getId()), d.SEASON.eq(season), d.DAY.eq(day))
                .fetchMap(Record2::value1, Record2::value2);
    }
}
