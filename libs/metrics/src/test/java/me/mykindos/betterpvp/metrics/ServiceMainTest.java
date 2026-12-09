package me.mykindos.betterpvp.metrics;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** A service reads its settings with fallbacks, and runs until its shutdown hook has closed it. */
class ServiceMainTest {

    @Test
    void anUnsetOrBlankSettingFallsBack() {
        final Map<String, String> settings = new HashMap<>();
        settings.put("SET", "15");
        settings.put("BLANK", " ");

        assertEquals("15", ServiceMain.setting(settings::get, "SET", "8"));
        assertEquals("8", ServiceMain.setting(settings::get, "BLANK", "8"));
        assertEquals("8", ServiceMain.setting(settings::get, "MISSING", "8"));
    }

    @Test
    void itReturnsOnceTheShutdownHookHasClosedTheService() throws Exception {
        final AtomicInteger closed = new AtomicInteger();

        ServiceMain.runUntilStopped("test-service", closed::incrementAndGet, Thread::start);

        assertEquals(1, closed.get());
    }

    @Test
    void aServiceThatFailsToCloseStillLetsTheJvmStop() {
        assertDoesNotThrow(() -> ServiceMain.runUntilStopped("test-service", () -> {
            throw new IllegalStateException("broken");
        }, Thread::start));
    }
}
