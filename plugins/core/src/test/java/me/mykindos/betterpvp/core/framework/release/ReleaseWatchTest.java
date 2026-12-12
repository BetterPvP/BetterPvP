package me.mykindos.betterpvp.core.framework.release;

import me.mykindos.betterpvp.core.framework.net.BusMessage;
import me.mykindos.betterpvp.core.framework.net.LabelLeases;
import me.mykindos.betterpvp.core.framework.net.RecordingMessageBus;
import me.mykindos.betterpvp.network.protocol.ReleaseMessages;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Watching for releases")
class ReleaseWatchTest {

    private final RecordingMessageBus bus = new RecordingMessageBus();
    private final FakeMarkers markers = new FakeMarkers();
    private final AtomicLong clock = new AtomicLong(1_000_000L);
    private final AtomicBoolean holder = new AtomicBoolean(true);
    private ReleaseWatch watch;

    @BeforeEach
    void setUp() throws Exception {
        final LabelLeases duties = mock(LabelLeases.class);
        when(duties.renew(anyString(), anyString(), anyString())).thenAnswer(call -> holder.get());
        watch = new ReleaseWatch(bus, () -> duties, markers, () -> "hub-1", clock::get);
    }

    @Test
    @DisplayName("announces everything the first time it holds the duty")
    void firstWatchAnnouncesAll() {
        markers.packs.put("staging", "4");

        watch.watch();

        assertEquals(List.of(ReleaseMessages.CONTENT, ReleaseMessages.TUNING, ReleaseMessages.PACK), topics());
        final BusMessage pack = bus.published.get(2);
        assertEquals("staging", pack.getOrDefault(ReleaseMessages.CHANNEL, ""));
        assertEquals("4", pack.getOrDefault(ReleaseMessages.MARKER, ""));
    }

    @Test
    @DisplayName("announces only what moved until it is time to repeat")
    void onlyMovedMarkersUntilRepeat() {
        watch.watch();
        bus.published.clear();

        clock.addAndGet(5_000L);
        watch.watch();
        assertTrue(bus.published.isEmpty(), "nothing moved");

        markers.content = "2026-11-28 10:00:00+00/3";
        clock.addAndGet(5_000L);
        watch.watch();
        assertEquals(List.of(ReleaseMessages.CONTENT), topics());
        assertEquals("2026-11-28 10:00:00+00/3", bus.published.get(0).getOrDefault(ReleaseMessages.MARKER, ""));

        bus.published.clear();
        clock.addAndGet(ReleaseMessages.REPEAT_INTERVAL_SECONDS * 1000L);
        watch.watch();
        assertEquals(List.of(ReleaseMessages.CONTENT, ReleaseMessages.TUNING), topics(), "a repeat says everything again");
    }

    @Test
    @DisplayName("stays quiet on a server that does not hold the duty")
    void quietWithoutDuty() {
        holder.set(false);

        watch.watch();

        assertTrue(bus.published.isEmpty());
    }

    @Test
    @DisplayName("keeps watching after the store could not be read")
    void survivesAnUnreadableStore() {
        markers.failing = true;
        watch.watch();
        assertTrue(bus.published.isEmpty());

        markers.failing = false;
        clock.addAndGet(5_000L);
        watch.watch();
        assertEquals(List.of(ReleaseMessages.CONTENT, ReleaseMessages.TUNING), topics());
    }

    private List<String> topics() {
        return bus.published.stream().map(BusMessage::getTopic).toList();
    }

    private static final class FakeMarkers implements ReleaseMarkers {
        private String content = "/0";
        private final Map<String, String> packs = new HashMap<>();
        private boolean failing;

        @Override
        public @NotNull String content() {
            if (failing) {
                throw new IllegalStateException("Postgres is down");
            }
            return content;
        }

        @Override
        public @NotNull String tuning() {
            return "/0//0//0";
        }

        @Override
        public @NotNull Map<String, String> packs() {
            return packs;
        }
    }
}
