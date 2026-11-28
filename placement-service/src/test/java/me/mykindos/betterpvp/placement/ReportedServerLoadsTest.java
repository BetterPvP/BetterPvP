package me.mykindos.betterpvp.placement;

import me.mykindos.betterpvp.network.protocol.PlacementMessages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Reading how full a server is from its load reports")
class ReportedServerLoadsTest {

    private final AtomicLong now = new AtomicLong(1_000_000L);
    private final ReportedServerLoads loads = new ReportedServerLoads(
            new ReportedServerLoads.Thresholds(0.75, 0.9, 40, 50, Duration.ofSeconds(30)), now::get);

    private void report(String server, long heapUsed, double mspt) {
        loads.record(server, Map.of(
                PlacementMessages.HEAP_USED, Long.toString(heapUsed),
                PlacementMessages.HEAP_MAX, "100",
                PlacementMessages.MSPT, Double.toString(mspt)));
    }

    @Test
    @DisplayName("a server that never reported is open")
    void unknownIsOpen() {
        assertEquals(Fullness.OPEN, loads.fullness("camp-a"));
    }

    @Test
    @DisplayName("heap after GC past a limit makes a server soft or hard full")
    void heap() {
        report("camp-a", 50, 10);
        assertEquals(Fullness.OPEN, loads.fullness("camp-a"));
        report("camp-a", 80, 10);
        assertEquals(Fullness.SOFT_FULL, loads.fullness("camp-a"));
        report("camp-a", 95, 10);
        assertEquals(Fullness.HARD_FULL, loads.fullness("camp-a"));
    }

    @Test
    @DisplayName("tick time past a limit makes a server soft or hard full")
    void tickTime() {
        report("camp-a", 10, 45);
        assertEquals(Fullness.SOFT_FULL, loads.fullness("camp-a"));
        report("camp-a", 10, 55);
        assertEquals(Fullness.HARD_FULL, loads.fullness("camp-a"));
    }

    @Test
    @DisplayName("a report older than its time to live counts for nothing")
    void staleReportIsOpen() {
        report("camp-a", 95, 60);
        now.addAndGet(Duration.ofSeconds(31).toMillis());

        assertEquals(Fullness.OPEN, loads.fullness("camp-a"));
    }
}
