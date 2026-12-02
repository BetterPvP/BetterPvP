package me.mykindos.betterpvp.smoke;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanTest {

    private static SmokeServer server;

    @BeforeAll
    static void boot() {
        server = SmokeServer.get();
    }

    @Test
    void playerCreatesAClanAndClaimsLand() throws Exception {
        final String name = Bot.randomName();
        final String clan = "C" + name.substring(5);

        try (Bot bot = Bot.join(server, name, Duration.ofSeconds(60))) {
            bot.command("clan create " + clan);
            bot.awaitChat(line -> line.contains("Successfully created clan " + clan), Duration.ofSeconds(15));
            final String clanId = server.awaitRow("SELECT id FROM clans WHERE name = ?", Duration.ofSeconds(15), clan);
            assertEquals("LEADER", server.awaitRow("SELECT rank FROM clan_members WHERE clan = ? AND member = ?",
                    Duration.ofSeconds(15), Long.parseLong(clanId), Bot.offlineUuid(name).toString()));

            // New players start in the travel hub, and land is only claimable in the main world. Core's /tp
            // shadows the vanilla one, so the namespaced command it is.
            final int seen = bot.teleports();
            final String reply = server.console("execute in minecraft:overworld run minecraft:teleport " + name + " 8 -60 8");
            assertTrue(reply.startsWith("Teleported"), "The console could not teleport " + name + ": " + reply);
            bot.awaitTeleport(seen, Duration.ofSeconds(10));
            bot.command("clan claim");
            bot.awaitChat(line -> line.contains("You claimed Territory"), Duration.ofSeconds(15));
            server.awaitRow("SELECT chunk FROM clan_territory WHERE clan = ?", Duration.ofSeconds(15), Long.parseLong(clanId));

            bot.quit(Duration.ofSeconds(10));
        }
    }
}
