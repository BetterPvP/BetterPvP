package me.mykindos.betterpvp.core.logging.appenders;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.components.clans.IClan;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.logging.CustomLogger;
import me.mykindos.betterpvp.core.logging.LogAppender;
import me.mykindos.betterpvp.core.logging.LoggerFactory;
import me.mykindos.betterpvp.core.logging.PendingLog;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.Logger;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Log lines reach the console, and through it Loki, with their action and context, and nothing writes them to the
 * database any more.
 */
@DisplayName("Log lines go to the console with their action and context, and nowhere else")
class ConsoleAppenderTest {

    private static final AtomicLong IDS = new AtomicLong();

    /** A Location holds its world weakly, so the test holds it to keep it from being collected mid-test. */
    private final World world = mockWorld();

    @Test
    @DisplayName("a submitted line with an action and context is printed with them")
    void aLineWithContextIsPrintedWithIt() {
        final Logger console = mock(Logger.class);
        final ConsoleAppender appender = new ConsoleAppender(console);
        LoggerFactory.getInstance().addAppender(appender);
        try {
            new CustomLogger("Shop").info("{} bought {}", "Steve", "bread").setAction("SHOP_BUY")
                    .addContext("Client", "0f2c").addContext("ClientName", "Steve").submit();

            verify(console, timeout(10_000))
                    .info("Steve bought bread action=SHOP_BUY Client=0f2c ClientName=Steve", (Throwable) null);
        } finally {
            LoggerFactory.getInstance().removeAppender(appender);
        }
    }

    @Test
    @DisplayName("a line without an action or context is printed as it is")
    void aPlainLineIsPrintedAsItIs() {
        assertEquals("server started", ConsoleAppender.line(log("INFO", "server started")));
    }

    @Test
    @DisplayName("context follows in key order, and a value with spaces, quotes or line breaks is quoted")
    void contextIsOrderedAndQuoted() {
        final PendingLog log = log("INFO", "moved").setAction("ITEM_INVENTORY_MOVE")
                .addContext("NewLocation", "(world, 1, 2, 3)")
                .addContext("Item", "a1b2")
                .addContext("Note", "said \"hi\"\nthen left")
                .addContext("Empty", "")
                .addContext("Missing", null);

        assertEquals("moved action=ITEM_INVENTORY_MOVE Empty=\"\" Item=a1b2 Missing=\"\""
                        + " NewLocation=\"(world, 1, 2, 3)\" Note=\"said \\\"hi\\\"\\nthen left\"",
                ConsoleAppender.line(log));
    }

    @Test
    @DisplayName("the player, clan and place helpers put their context on the line")
    void playerClanAndPlaceContextIsPrinted() {
        final PendingLog log = log("INFO", "allied").addClientContext(steve())
                .addClientContext(alex(), true)
                .addClanContext(clan(1, "Wolves"))
                .addClanContext(clan(2, "Bears"), true)
                .addLocationContext(new Location(world, 3, 70, 4));

        assertEquals("allied Clan=1 ClanName=Wolves Client=" + STEVE + " ClientName=Steve"
                        + " Location=\"(world, 3, 70, 4)\" TargetClan=2 TargetClanName=Bears TargetClient=" + ALEX
                        + " TargetClientName=Alex",
                ConsoleAppender.line(log));
    }

    @Test
    @DisplayName("the client, target and block helpers put their context on the line")
    void clientTargetAndBlockContextIsPrinted() {
        final Location chest = new Location(world, 1, 64, 2);
        final Block block = mock(Block.class);
        when(block.getType()).thenReturn(Material.CHEST);
        when(block.getLocation()).thenReturn(chest);
        final PendingLog log = log("INFO", "opened").addClientContext(alex(), false)
                .addClientContext(steve(), true)
                .addBlockContext(block);

        assertEquals("opened Block=CHEST Client=" + ALEX + " ClientName=Alex Location=\"(world, 1, 64, 2)\""
                        + " TargetClient=" + STEVE + " TargetClientName=Steve",
                ConsoleAppender.line(log));

        final PendingLog alone = log("INFO", "seen").addClientContext(steve(), false);
        assertEquals("seen Client=" + STEVE + " ClientName=Steve", ConsoleAppender.line(alone));
    }

    @Test
    @DisplayName("the item helper puts the item's id and key on the line, and refuses an item without them")
    void itemAndBlockStateContextIsPrinted() {
        final Location barrel = new Location(world, 5, 60, 6);
        final BlockState state = mock(BlockState.class);
        when(state.getType()).thenReturn(Material.BARREL);
        when(state.getLocation()).thenReturn(barrel);
        final UUID id = UUID.fromString("00000000-0000-0000-0000-0000000000c0");
        final ItemRegistry registry = mock(ItemRegistry.class);
        final BaseItem sword = mock(BaseItem.class);
        when(registry.getKey(sword)).thenReturn(new NamespacedKey("betterpvp", "sword"));
        final UUIDProperty property = mock(UUIDProperty.class);
        when(property.getUniqueId()).thenReturn(id);
        final ItemInstance item = mock(ItemInstance.class);
        when(item.getBaseItem()).thenReturn(sword);
        when(item.getComponent(UUIDProperty.class)).thenReturn(Optional.of(property));

        final PendingLog log = log("INFO", "stored").addBlockContext(state).addItemContext(registry, item);

        assertEquals("stored Block=BARREL Item=" + id + " ItemName=betterpvp:sword Location=\"(world, 5, 60, 6)\"",
                ConsoleAppender.line(log));

        final ItemInstance plain = mock(ItemInstance.class);
        when(plain.getComponent(UUIDProperty.class)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> log("INFO", "x").addItemContext(registry, plain));
        final ItemInstance unregistered = mock(ItemInstance.class);
        final BaseItem unknown = mock(BaseItem.class);
        when(unregistered.getBaseItem()).thenReturn(unknown);
        when(unregistered.getComponent(UUIDProperty.class)).thenReturn(Optional.of(property));
        assertThrows(IllegalArgumentException.class, () -> log("INFO", "x").addItemContext(registry, unregistered));
    }

    @Test
    @DisplayName("each level is printed at its own level, with a thrown exception's trace")
    void levelsAndExceptionsArePrinted() {
        final Logger console = mock(Logger.class);
        final ConsoleAppender appender = new ConsoleAppender(console);
        final IllegalStateException failure = new IllegalStateException("no funds");

        appender.append(new PendingLog(IDS.incrementAndGet(), "Test", "ERROR", "could not pay",
                System.currentTimeMillis(), new Object[]{"Steve", failure}).addContext("Client", "0f2c"));
        appender.append(log("WARN", "slow"));
        appender.append(log("TRACE", "tick"));
        appender.append(log("debug", "noise"));
        appender.append(log("INFO", "fine"));

        final ArgumentCaptor<Throwable> thrown = ArgumentCaptor.forClass(Throwable.class);
        verify(console).error(eq("could not pay Client=0f2c"), thrown.capture());
        assertSame(failure, thrown.getValue());
        verify(console).warn(eq("slow"), isNull(Throwable.class));
        verify(console).trace(eq("tick"), isNull(Throwable.class));
        verify(console).debug(eq("noise"), isNull(Throwable.class));
        verify(console).info(eq("fine"), isNull(Throwable.class));
    }

    @Test
    @DisplayName("the console appender is the only appender core ships, so no line reaches the database")
    void theConsoleIsTheOnlyAppender() throws Exception {
        final Path root = Path.of(System.getProperty("repo.root"), "plugins", "core", "src", "main", "java");
        final List<String> appenders;
        try (Stream<Path> files = Files.walk(root)) {
            appenders = files.filter(file -> file.toString().endsWith(".java"))
                    .map(file -> root.relativize(file).toString().replace('\\', '.').replace('/', '.')
                            .replaceAll("\\.java$", ""))
                    .map(ConsoleAppenderTest::load)
                    .filter(type -> type != null && LogAppender.class.isAssignableFrom(type) && !type.isInterface()
                            && !Modifier.isAbstract(type.getModifiers()))
                    .map(Class::getName)
                    .toList();
        }

        assertEquals(List.of(ConsoleAppender.class.getName()), appenders);
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name, false, ConsoleAppenderTest.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private static final UUID STEVE = UUID.fromString("00000000-0000-0000-0000-00000000005e");
    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    private static World mockWorld() {
        final World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        return world;
    }

    private static Player steve() {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(STEVE);
        when(player.getName()).thenReturn("Steve");
        return player;
    }

    private static Client alex() {
        final Client client = mock(Client.class);
        when(client.getUuid()).thenReturn(ALEX.toString());
        when(client.getName()).thenReturn("Alex");
        return client;
    }

    private static IClan clan(long id, String name) {
        final IClan clan = mock(IClan.class);
        when(clan.getId()).thenReturn(id);
        when(clan.getName()).thenReturn(name);
        return clan;
    }

    private static PendingLog log(String level, String message) {
        return new PendingLog(IDS.incrementAndGet(), "Test", level, message, System.currentTimeMillis(), null);
    }
}
