package me.mykindos.betterpvp.smoke;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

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
        final String name = "Smoke" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);

        try (Bot bot = Bot.join(server, name, Duration.ofSeconds(60))) {
            bot.awaitChat(line -> line.contains("New> " + name), Duration.ofSeconds(15));
            assertEquals(name, clientName(name), "Core saved no client row");

            // A few seconds in the world catches the kicks a client gets for missing ticks or movement
            Thread.sleep(5_000);
            assertTrue(bot.isConnected(), () -> name + " was dropped: " + Bot.plain(bot.disconnectReason().getNow(null)));

            bot.quit(Duration.ofSeconds(10));
        }

        server.awaitLog(name + " left the game", Duration.ofSeconds(15));
        assertTrue(server.log().stream().noneMatch(line -> line.contains(name) && line.contains("Exception")),
                "The server logged an exception for " + name);
    }

    private static String clientName(String name) throws Exception {
        try (Connection connection = server.database();
             PreparedStatement query = connection.prepareStatement("SELECT name FROM clients WHERE uuid = ?")) {
            query.setString(1, Bot.offlineUuid(name).toString());
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }
}
