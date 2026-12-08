package me.mykindos.betterpvp.core.logging.appenders;

import me.mykindos.betterpvp.core.logging.LogAppender;
import me.mykindos.betterpvp.core.logging.PendingLog;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Prints every log line to the server console, from where Alloy sends it to Loki. A line's action and context follow
 * its message as {@code key=value} pairs, so LogQL's {@code logfmt} parser can filter on them.
 */
public class ConsoleAppender implements LogAppender {

    private final Logger logger;

    public ConsoleAppender() {
        this(LoggerFactory.getLogger(ConsoleAppender.class));
    }

    ConsoleAppender(@NotNull Logger logger) {
        this.logger = logger;
    }

    @Override
    public void append(PendingLog pendingLog) {
        final String line = line(pendingLog);
        final Throwable thrown = thrown(pendingLog.getArgs());
        switch (String.valueOf(pendingLog.getLevel()).toUpperCase(Locale.ROOT)) {
            case "ERROR" -> logger.error(line, thrown);
            case "WARN" -> logger.warn(line, thrown);
            case "TRACE" -> logger.trace(line, thrown);
            case "DEBUG" -> logger.debug(line, thrown);
            default -> logger.info(line, thrown);
        }
    }

    /** The message, then the action and each context entry, in key order, as {@code key=value}. */
    static String line(PendingLog pendingLog) {
        final StringBuilder line = new StringBuilder(pendingLog.getMessage() == null ? "" : pendingLog.getMessage());
        final String action = pendingLog.getAction();
        if (action != null && !action.isEmpty()) {
            line.append(" action=").append(value(action));
        }
        if (pendingLog.getContext() != null) {
            for (Map.Entry<String, String> entry : new TreeMap<>(pendingLog.getContext()).entrySet()) {
                line.append(' ').append(entry.getKey()).append('=').append(value(entry.getValue()));
            }
        }
        return line.toString();
    }

    /** The value as it is, or in quotes when it is empty or holds a space, a quote, an equals sign or a line break. */
    private static String value(@Nullable String value) {
        if (value == null) {
            return "\"\"";
        }
        if (!value.isEmpty() && value.chars().noneMatch(c -> Character.isWhitespace(c) || c == '"' || c == '=' || c == '\\')) {
            return value;
        }
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + '"';
    }

    /** The exception among the log's arguments, printed with its trace after the line. */
    private static @Nullable Throwable thrown(Object @Nullable [] args) {
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof Throwable throwable) {
                    return throwable;
                }
            }
        }
        return null;
    }
}
