package me.mykindos.betterpvp.smoke;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class JoinTest {

    private static SmokeServer server;

    @BeforeAll
    static void boot() {
        server = SmokeServer.get();
    }

    @Test
    void everyPluginEnables() {
        final String failure = server.log().stream()
                .filter(line -> line.contains("Error occurred while enabling") || line.contains("Could not load plugin"))
                .findFirst()
                .orElse(null);
        if (failure != null) {
            fail("A plugin failed to start: " + failure.strip());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Core", "Clans", "Champions", "Shops", "Progression"})
    void pluginEnabled(String plugin) {
        assertTrue(server.log().stream().anyMatch(line -> line.contains("Enabling " + plugin + " v")),
                plugin + " never enabled");
    }

    @Test
    void newPlayerGetsAClientAndLeavesCleanly() throws Exception {
        final String name = Bot.randomName();

        try (Bot bot = Bot.join(server, name, Duration.ofSeconds(60))) {
            bot.awaitChat(line -> line.contains("New> " + name), Duration.ofSeconds(15));
            assertEquals(name, server.awaitRow("SELECT name FROM clients WHERE uuid = ?", Duration.ofSeconds(10),
                    Bot.offlineUuid(name).toString()));

            // A few seconds in the world catches the kicks a client gets for missing ticks or movement
            Thread.sleep(5_000);
            assertTrue(bot.isConnected(), () -> name + " was dropped: " + Bot.plain(bot.disconnectReason().getNow(null)));

            bot.quit(Duration.ofSeconds(10));
        }

        // The quit the bot asked for, not a kick, which logs its own reason
        server.awaitLog(name + " lost connection: Disconnected", Duration.ofSeconds(15));
        assertTrue(server.log().stream().noneMatch(line -> line.contains(name) && line.contains("Exception")),
                "The server logged an exception for " + name);
    }
}
