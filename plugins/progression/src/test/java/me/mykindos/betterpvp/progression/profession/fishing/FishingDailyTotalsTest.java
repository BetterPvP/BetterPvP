package me.mykindos.betterpvp.progression.profession.fishing;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import me.mykindos.betterpvp.progression.profession.fishing.data.CaughtFish;
import me.mykindos.betterpvp.progression.profession.fishing.fish.Fish;
import me.mykindos.betterpvp.progression.profession.fishing.repository.FishingRepository;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_FISHING_DAILY;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Catches are kept as one row per player and UTC day, and the boards sum those rows over a calendar window. */
class FishingDailyTotalsTest {

    private PluginHarness<Progression, ProgressionComponent> harness;
    private FishingRepository repository;
    private DSLContext ctx;
    private int season;

    @BeforeEach
    void setUp() {
        harness = ProgressionHarness.boot(FishingFeature.class);
        repository = harness.getComponent().fishingHandler().getFishingRepository();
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
    @DisplayName("N catches by one player on one day flush as a single upsert row, and the next flush adds to it")
    void catchesOnOneDayAreOneUpsert() {
        final Client client = harness.client(harness.join("Angler"));
        final Instant noon = Instant.parse("2026-12-06T12:00:00Z");
        final int[] weights = {3, 9, 9, 4, 7};
        for (int i = 0; i < weights.length; i++) {
            repository.saveFish(client, fish("Fish" + i, weights[i]), noon.plusSeconds(i));
        }

        assertEquals(1, repository.saveAllFish(false));
        assertEquals("5 32 9 Fish1", day(client, "2026-12-06"));

        repository.saveFish(client, fish("Pike", 12), noon.plusSeconds(60));
        repository.saveFish(client, fish("Minnow", 1), noon.plusSeconds(61));
        assertEquals(1, repository.saveAllFish(false));
        assertEquals("7 45 12 Pike", day(client, "2026-12-06"));

        repository.saveFish(client, fish("Carp", 5), noon.plusSeconds(120));
        repository.saveAllFish(false);
        assertEquals("8 50 12 Pike", day(client, "2026-12-06"), "a smaller fish keeps the biggest and its type");
    }

    @Test
    @DisplayName("A catch either side of UTC midnight lands on two days")
    void catchesEitherSideOfMidnightAreTwoDays() {
        final Client client = harness.client(harness.join("Angler"));
        final Instant midnight = Instant.parse("2026-12-06T00:00:00Z");
        repository.saveFish(client, fish("Cod", 4), midnight.minusSeconds(1));
        repository.saveFish(client, fish("Salmon", 6), midnight);

        assertEquals(2, repository.saveAllFish(false));
        assertEquals("1 4 4 Cod", day(client, "2026-12-05"));
        assertEquals("1 6 6 Salmon", day(client, "2026-12-06"));
    }

    @ParameterizedTest
    @EnumSource(TemporalSort.class)
    @DisplayName("Each board returns the top ten of its calendar window this season")
    void theBoardsSumTheirWindow(TemporalSort window) {
        final List<Row> rows = seed();
        final LocalDate first = window.firstDay(LocalDate.now(ZoneOffset.UTC));
        final List<Row> counted = rows.stream()
                .filter(row -> row.season == season && (first == null || !row.day.isBefore(first)))
                .toList();

        final Map<UUID, Long> counts = new HashMap<>();
        final Map<UUID, Long> weights = new HashMap<>();
        for (Row row : counted) {
            counts.merge(row.player, (long) row.count, Long::sum);
            weights.merge(row.player, row.count * 3L, Long::sum);
        }
        assertEquals(topTen(counts), repository.getTopFishCaughtCount(window).join());
        assertEquals(topTen(weights), repository.getTopFishWeightSum(window).join());

        final Set<String> biggest = counted.stream()
                .sorted(Comparator.comparingInt((Row row) -> row.count).reversed())
                .limit(10)
                .map(row -> row.player + " " + row.count + " T" + row.dayIndex)
                .collect(Collectors.toSet());
        assertEquals(biggest, repository.getBiggestFishOverall(window).join().values().stream()
                .map(fish -> fish.getClient() + " " + fish.getWeight() + " " + fish.getType())
                .collect(Collectors.toSet()));

        final UUID player = rows.getFirst().player;
        assertEquals(counts.getOrDefault(player, 0L), repository.getFishCaught(player, window).join());
        assertEquals(weights.getOrDefault(player, 0L), repository.getWeightCaught(player, window).join());
        final CaughtFish mine = repository.getBiggestFishForGamer(player, window).join();
        assertEquals(counted.stream().filter(row -> row.player.equals(player)).mapToInt(row -> row.count).max().orElse(-1),
                mine == null ? -1 : mine.getWeight());
    }

    /**
     * Twelve players with a row on today, the first day of this week and month, the day before this month and 40 days
     * ago, and one in another season. Each row's count is unique, so no two players or rows tie.
     */
    private List<Row> seed() {
        final LocalDate today = LocalDate.now(ZoneOffset.UTC);
        final List<LocalDate> days = new ArrayList<>(new LinkedHashSet<>(List.of(today, TemporalSort.WEEKLY.firstDay(today),
                TemporalSort.MONTHLY.firstDay(today), today.withDayOfMonth(1).minusDays(1), today.minusDays(40))));
        final List<Row> rows = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            final UUID player = UUID.randomUUID();
            ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", 1000L + i, player.toString(), "Angler" + i);
            for (int j = 0; j < days.size(); j++) {
                rows.add(new Row(player, 1000L + i, season, days.get(j), j, ((i * 31 + j * 17) % 23 + 1) * 1000 + i * 7 + j));
            }
            rows.add(new Row(player, 1000L + i, season + 1, today, 9, 100_000 + i));
        }
        final var d = PROGRESSION_FISHING_DAILY;
        for (Row row : rows) {
            ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.FISH_COUNT, d.TOTAL_WEIGHT, d.BIGGEST_WEIGHT, d.BIGGEST_TYPE)
                    .values(row.client, row.season, row.day, row.count, row.count * 3L, row.count, "T" + row.dayIndex)
                    .execute();
        }
        return rows;
    }

    private static Map<UUID, Long> topTen(Map<UUID, Long> totals) {
        return totals.entrySet().stream()
                .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                .limit(10)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private String day(Client client, String day) {
        final var d = PROGRESSION_FISHING_DAILY;
        final Record row = ctx.select(d.FISH_COUNT, d.TOTAL_WEIGHT, d.BIGGEST_WEIGHT, d.BIGGEST_TYPE).from(d)
                .where(d.CLIENT.eq(client.getId()), d.SEASON.eq(season), d.DAY.eq(LocalDate.parse(day)))
                .fetchSingle();
        return row.get(0) + " " + row.get(1) + " " + row.get(2) + " " + row.get(3);
    }

    private static Fish fish(String type, int weight) {
        return new Fish(UUID.randomUUID(), type, weight);
    }

    private record Row(UUID player, long client, int season, LocalDate day, int dayIndex, int count) {
    }
}
