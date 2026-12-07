package me.mykindos.betterpvp.core.logging.appenders;

import me.mykindos.betterpvp.core.logging.CustomLogger;
import me.mykindos.betterpvp.core.logging.LogAppender;
import me.mykindos.betterpvp.core.logging.LoggerFactory;
import me.mykindos.betterpvp.core.logging.PendingLog;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.Logger;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * Log lines reach the console, and through it Loki, with their action and context, and nothing writes them to the
 * database any more.
 */
@DisplayName("Log lines go to the console with their action and context, and nowhere else")
class ConsoleAppenderTest {

    private static final AtomicLong IDS = new AtomicLong();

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

    private static PendingLog log(String level, String message) {
        return new PendingLog(IDS.incrementAndGet(), "Test", level, message, System.currentTimeMillis(), null);
    }
}
