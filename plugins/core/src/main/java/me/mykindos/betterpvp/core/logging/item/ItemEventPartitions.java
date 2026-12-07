package me.mykindos.betterpvp.core.logging.item;

import org.jooq.DSLContext;

import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The monthly partitions of {@code item_events}, named {@code item_events_YYYY_MM} and bounded in UTC, the way its
 * migration creates the first three.
 */
public final class ItemEventPartitions {

    private static final Pattern NAME = Pattern.compile("item_events_(\\d{4})_(\\d{2})");

    private ItemEventPartitions() {
    }

    /** The month that holds rows from now. */
    public static YearMonth currentMonth() {
        return YearMonth.now(ZoneOffset.UTC);
    }

    /** The months that have a partition, oldest first. */
    public static List<YearMonth> existing(DSLContext ctx) {
        return ctx.fetch("""
                        SELECT c.relname FROM pg_inherits i JOIN pg_class c ON c.oid = i.inhrelid
                        WHERE i.inhparent = 'item_events'::regclass""")
                .getValues(0, String.class).stream()
                .map(NAME::matcher)
                .filter(Matcher::matches)
                .map(m -> YearMonth.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))))
                .sorted()
                .toList();
    }

    /** Creates the partition for {@code month}. Callers check {@link #existing} first. */
    public static void create(DSLContext ctx, YearMonth month) {
        ctx.execute("CREATE TABLE IF NOT EXISTS " + name(month) + " PARTITION OF item_events FOR VALUES FROM ('"
                + start(month) + "') TO ('" + start(month.plusMonths(1)) + "')");
    }

    /** Drops the partition for {@code month} and every row in it. */
    public static void drop(DSLContext ctx, YearMonth month) {
        ctx.execute("DROP TABLE IF EXISTS " + name(month));
    }

    static String name(YearMonth month) {
        return "item_events_%04d_%02d".formatted(month.getYear(), month.getMonthValue());
    }

    private static String start(YearMonth month) {
        return "%04d-%02d-01 00:00:00+00".formatted(month.getYear(), month.getMonthValue());
    }
}
