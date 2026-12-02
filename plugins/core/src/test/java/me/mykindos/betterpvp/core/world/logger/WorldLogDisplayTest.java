package me.mykindos.betterpvp.core.world.logger;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.world.logger.commands.subcommands.TestWorldLogCommands;
import me.mykindos.betterpvp.core.world.logger.formatters.WorldLogFormatter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("Inspecting a block shows its logs, each in its own words, a page at a time")
class WorldLogDisplayTest {

    private ServerMock server;
    private WorldMock world;
    private PlayerMock player;
    private Realm originalRealm;
    private Locale originalLocale;
    private WorldLogRepository repository;
    private WorldLogHandler handler;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("inspected");
        player = server.addPlayer();
        originalRealm = Core.getCurrentRealm();
        originalLocale = Locale.getDefault();
        Locale.setDefault(Locale.ROOT);
        Core.setCurrentRealm(new Realm(5, new Server(5, "display"), new Season(5, "test", LocalDate.now())));
        final Database database = TestPostgres.create(null, "world_log_display");
        repository = new WorldLogRepository(database, mock(Core.class));
        handler = new WorldLogHandler(repository);
    }

    @AfterEach
    void tearDown() {
        Locale.setDefault(originalLocale);
        Core.setCurrentRealm(originalRealm);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("every logged action has a formatter, and block changes name who did what to which block")
    void everyActionHasAFormatter() {
        assertEquals(12, handler.getFormatters().size());
        handler.getFormatters().forEach((action, formatter) -> assertEquals(action, formatter.requiredAction()));

        assertEquals(" - Steve broke stone", line(WorldLogAction.BLOCK_BREAK, "PlayerName", "Steve"));
        assertEquals(" + Steve placed stone", line(WorldLogAction.BLOCK_PLACE, "PlayerName", "Steve"));
        assertEquals(" - UNKNOWN broke stone", line(WorldLogAction.BLOCK_BREAK, "Other", "x"));
    }

    private String line(WorldLogAction action, String key, String value) {
        final WorldLog log = WorldLog.builder().world("inspected").blockX(1).blockY(64).blockZ(1).action(action)
                .material("STONE").metadata(key, value).time(Instant.now()).build();
        final WorldLogFormatter formatter = handler.getFormatters().get(action.name());
        return plain(formatter.getPrefix().append(formatter.format(log)));
    }

    @Test
    @DisplayName("how long ago is shown in the largest whole unit, to two places")
    void howLongAgoUsesTheLargestUnit() {
        assertEquals("1.50/m ago", WorldLogTimeFormat.toDuration(Instant.now().minus(Duration.ofSeconds(90))));
        assertEquals("2.00/d ago", WorldLogTimeFormat.toDuration(Instant.now().minus(Duration.ofDays(2))));
        assertEquals("0/s ago", WorldLogTimeFormat.toDuration(Instant.now().plusSeconds(5)));
    }

    @Test
    @DisplayName("a new log is stamped now and waits to be saved, and each player keeps one session")
    void logsWaitAndSessionsAreKept() {
        final WorldLog log = WorldLog.builder().world("inspected").blockX(1).blockY(1).blockZ(1)
                .action(WorldLogAction.BLOCK_BREAK).material("STONE").build();

        handler.addLog(log);

        assertNotNull(log.getTime());
        assertTrue(Duration.between(log.getTime(), Instant.now()).toSeconds() < 5);
        assertEquals(List.of(log), handler.getPendingLogs());
        assertSame(handler.getSession(player.getUniqueId()), handler.getSession(player.getUniqueId()));
    }

    @Test
    @DisplayName("a page lists its logs oldest first, under a header, with page links when there are more")
    void aPageListsItsLogs() {
        save(35);
        final WorldLogSession session = session();

        handler.displayResults(player, session, 1);
        final List<String> lines = messages(12);

        assertEquals(12, lines.size());
        assertTrue(lines.get(1).contains("Steve9"), lines.get(1));
        assertTrue(lines.get(10).contains("Steve0"), lines.get(10));
        assertTrue(lines.getLast().contains(" | 2 | "), lines.getLast());
    }

    @Test
    @DisplayName("a block with no logs says so")
    void noLogsSaysSo() {
        handler.displayResults(player, session(), 1);

        assertEquals(1, messages(1).size());
    }

    @Test
    @DisplayName("a page past the end, or one that isn't a number, is refused")
    void badPagesAreRefused() {
        save(25);
        final WorldLogSession session = handler.getSession(player.getUniqueId());
        session.setBlock(world.getBlockAt(1, 64, 1));
        repository.processSession(session, 1);
        session.setCurrentPage(1);

        TestWorldLogCommands.page(handler).execute(player, mock(Client.class), "9");
        TestWorldLogCommands.page(handler).execute(player, mock(Client.class), "two");
        assertEquals(1, session.getCurrentPage());

        TestWorldLogCommands.page(handler).execute(player, mock(Client.class), "2");
        assertEquals(2, session.getCurrentPage());
    }

    @Test
    @Disabled("CLANS-267: a block's last page of logs can't be opened")
    @DisplayName("the last page of a block's logs can be opened")
    void theLastPageOpens() {
        save(12);
        final WorldLogSession session = handler.getSession(player.getUniqueId());
        session.setBlock(world.getBlockAt(1, 64, 1));
        repository.processSession(session, 1);

        TestWorldLogCommands.page(handler).execute(player, mock(Client.class), "2");

        assertEquals(2, session.getCurrentPage());
    }

    private void save(int count) {
        final Instant now = Instant.now();
        final List<WorldLog> logs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            logs.add(WorldLog.builder().world("inspected").blockX(1).blockY(64).blockZ(1)
                    .action(WorldLogAction.BLOCK_PLACE).material("STONE").metadata(new HashMap<>())
                    .metadata("PlayerName", "Steve" + i).time(now.minusSeconds(i)).build());
        }
        repository.saveLogs(logs);
    }

    private WorldLogSession session() {
        final WorldLogSession session = handler.getSession(player.getUniqueId());
        final Block block = world.getBlockAt(new Location(world, 1, 64, 1));
        session.setBlock(block);
        return session;
    }

    private List<String> messages(int count) {
        final List<String> lines = new ArrayList<>();
        final long deadline = System.currentTimeMillis() + 5_000;
        while (lines.size() < count && System.currentTimeMillis() < deadline) {
            final Component next = player.nextComponentMessage();
            if (next == null) {
                Thread.onSpinWait();
                continue;
            }
            lines.add(plain(next));
        }
        return lines;
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
