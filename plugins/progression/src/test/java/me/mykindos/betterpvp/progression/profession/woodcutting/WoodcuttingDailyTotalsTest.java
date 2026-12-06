package me.mykindos.betterpvp.progression.profession.woodcutting;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.framework.feature.PluginHarness;
import me.mykindos.betterpvp.core.stats.sort.TemporalSort;
import me.mykindos.betterpvp.progression.Progression;
import me.mykindos.betterpvp.progression.ProgressionComponent;
import me.mykindos.betterpvp.progression.ProgressionHarness;
import me.mykindos.betterpvp.progression.profession.woodcutting.repository.WoodcuttingRepository;
import org.jooq.DSLContext;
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
import java.util.UUID;
import java.util.stream.Collectors;

import static me.mykindos.betterpvp.progression.database.jooq.Tables.PROGRESSION_WOODCUTTING_DAILY;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Chopped logs are kept as one row per player and UTC day, and the board sums this season's rows over its window. */
class WoodcuttingDailyTotalsTest {

    private PluginHarness<Progression, ProgressionComponent> harness;
    private WoodcuttingRepository repository;
    private DSLContext ctx;
    private int season;

    @BeforeEach
    void setUp() {
        MockBukkitGaps.fillDefaultAttributeModifiers();
        harness = ProgressionHarness.boot(WoodcuttingFeature.class);
        repository = harness.getComponent().woodcuttingHandler().getWoodcuttingRepository();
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
    @DisplayName("Logs chopped on one day flush as one upsert row, and a chop after UTC midnight starts the next day")
    void logsAreSummedPerUtcDay() {
        final Client client = harness.client(harness.join("Lumberjack"));
        final Instant midnight = Instant.parse("2026-12-06T00:00:00Z");
        for (int i = 1; i <= 4; i++) {
            repository.saveChoppedLog(client, i, midnight.minusSeconds(60L * i));
        }
        assertEquals(1, repository.processQueuedChoppedLogs(false));
        repository.saveChoppedLog(client, 5, midnight.minusSeconds(1));
        repository.saveChoppedLog(client, 7, midnight);

        assertEquals(2, repository.processQueuedChoppedLogs(false));
        assertEquals(Map.of(LocalDate.parse("2026-12-05"), 15L, LocalDate.parse("2026-12-06"), 7L),
                ctx.select(PROGRESSION_WOODCUTTING_DAILY.DAY, PROGRESSION_WOODCUTTING_DAILY.LOGS)
                        .from(PROGRESSION_WOODCUTTING_DAILY)
                        .where(PROGRESSION_WOODCUTTING_DAILY.CLIENT.eq(client.getId()))
                        .fetchMap(PROGRESSION_WOODCUTTING_DAILY.DAY, PROGRESSION_WOODCUTTING_DAILY.LOGS));
    }

    @ParameterizedTest
    @EnumSource(TemporalSort.class)
    @DisplayName("The board returns the top ten of its calendar window, this season only")
    void theBoardSumsItsWindowThisSeason(TemporalSort window) {
        final LocalDate today = LocalDate.now(ZoneOffset.UTC);
        final List<LocalDate> days = List.of(today, TemporalSort.WEEKLY.firstDay(today), today.withDayOfMonth(1),
                today.withDayOfMonth(1).minusDays(1), today.minusDays(40)).stream().distinct().toList();
        final LocalDate first = window.firstDay(today);
        final Map<UUID, Long> expected = new HashMap<>();
        final var d = PROGRESSION_WOODCUTTING_DAILY;
        for (int i = 0; i < 12; i++) {
            final UUID player = UUID.randomUUID();
            ctx.execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", 2000L + i, player.toString(), "Lumberjack" + i);
            for (int j = 0; j < days.size(); j++) {
                // Unique per player in every window, so the tenth and eleventh never tie
                final long logs = ((i * 31L + j * 17) % 23 + 1) * 1000 + i * 7 + j;
                ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.LOGS).values(2000L + i, season, days.get(j), logs).execute();
                if (first == null || !days.get(j).isBefore(first)) {
                    expected.merge(player, logs, Long::sum);
                }
            }
            // Another season's logs would top every board if they counted
            ctx.insertInto(d, d.CLIENT, d.SEASON, d.DAY, d.LOGS).values(2000L + i, season + 1, today, 1_000_000L).execute();
        }

        assertEquals(expected.entrySet().stream()
                        .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed())
                        .limit(10)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)),
                repository.getTopLogsChoppedByCount(window).join());
        expected.forEach((player, logs) -> assertEquals(logs, repository.getLogsChopped(player, window).join()));
    }
}
