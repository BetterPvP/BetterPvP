package me.mykindos.betterpvp.core.logging.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.Value;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.jetbrains.annotations.Nullable;
import org.jooq.Field;
import org.jooq.InsertValuesStepN;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Reads and writes {@code item_events}. Every method blocks, so call them off the main thread.
 */
@Singleton
public class ItemEventRepository {

    /** The most steps one trail shows, newest first, so a busy player's menu stays bounded. */
    static final int MAX_EVENTS = 5000;
    /** Rows per insert statement, well under Postgres's limit of bind values per statement. */
    private static final int INSERT_CHUNK = 1000;

    private static final Table<Record> ITEM_EVENTS = DSL.table(DSL.name("item_events"));
    private static final Field<OffsetDateTime> OCCURRED = DSL.field(DSL.name("occurred"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<Integer> REALM = DSL.field(DSL.name("realm"), SQLDataType.INTEGER);
    private static final Field<UUID> ITEM = DSL.field(DSL.name("item_uuid"), SQLDataType.UUID);
    private static final Field<String> ITEM_KEY = DSL.field(DSL.name("item_key"), SQLDataType.CLOB);
    private static final Field<String> ACTION = DSL.field(DSL.name("action"), SQLDataType.CLOB);
    private static final Field<UUID> PLAYER = DSL.field(DSL.name("player_id"), SQLDataType.UUID);
    private static final Field<UUID> OTHER_PLAYER = DSL.field(DSL.name("other_player_id"), SQLDataType.UUID);
    private static final Field<String> SERVER = DSL.field(DSL.name("server"), SQLDataType.CLOB);
    private static final Field<String> WORLD = DSL.field(DSL.name("world"), SQLDataType.CLOB);
    private static final Field<Integer> X = DSL.field(DSL.name("x"), SQLDataType.INTEGER);
    private static final Field<Integer> Y = DSL.field(DSL.name("y"), SQLDataType.INTEGER);
    private static final Field<Integer> Z = DSL.field(DSL.name("z"), SQLDataType.INTEGER);
    private static final Field<String> CONTAINER = DSL.field(DSL.name("container_type"), SQLDataType.CLOB);
    private static final Field<String> DETAIL = DSL.field(DSL.name("detail"), SQLDataType.CLOB);

    private final Database database;
    private final Core core;

    @Inject
    ItemEventRepository(Database database, Core core) {
        this.database = database;
        this.core = core;
    }

    /** Runs {@code task} off the main thread, where reading the trail belongs. */
    public void runAsync(Runnable task) {
        UtilServer.runTaskAsync(core, task);
    }

    /** Runs {@code task} on the main thread, where trail menus are built. */
    public void runSync(Runnable task) {
        UtilServer.runTask(core, task);
    }

    /** Stores the events. */
    public void insert(List<ItemEvent> events) {
        for (int from = 0; from < events.size(); from += INSERT_CHUNK) {
            InsertValuesStepN<Record> insert = database.getDslContext().insertInto(ITEM_EVENTS, List.of(OCCURRED, REALM,
                    ITEM, ITEM_KEY, ACTION, PLAYER, OTHER_PLAYER, SERVER, WORLD, X, Y, Z, CONTAINER, DETAIL));
            for (ItemEvent event : events.subList(from, Math.min(events.size(), from + INSERT_CHUNK))) {
                insert = insert.values(event.getOccurred().atOffset(ZoneOffset.UTC), event.getRealm(), event.getItem(),
                        event.getItemKey(),
                        DSL.field("{0}::item_action", String.class, DSL.val(event.getAction().name())),
                        event.getPlayer(), event.getOtherPlayer(), event.getServer(), event.getWorld(), event.getX(),
                        event.getY(), event.getZ(), event.getContainerType(), event.getDetail());
            }
            insert.execute();
        }
    }

    /**
     * The items in this realm's trails whose id contains {@code part}, case ignored, most recently seen first, each
     * with its key. Ids are compared as {@link UUID#toString()} writes them, in lower case.
     */
    public List<ItemMatch> findItems(String part, int limit) {
        return database.getDslContext().resultQuery("""
                        SELECT item_uuid::text, max(item_key), max(occurred) AS last
                        FROM item_events
                        WHERE realm = {0} AND item_uuid::text LIKE {1}
                        GROUP BY item_uuid
                        ORDER BY last DESC
                        LIMIT {2}""",
                DSL.val(Core.getCurrentRealm().getId()), DSL.val("%" + part.toLowerCase(Locale.ROOT) + "%"),
                DSL.val(limit))
                .fetch(row -> new ItemMatch(row.get(0, String.class), row.get(1, String.class)));
    }

    /**
     * An item found in the trails: its id, and its key.
     */
    @Value
    public static class ItemMatch {
        String id;
        @Nullable String name;
    }

    /**
     * This realm's steps whose {@code key} is {@code value}, newest first, as the logs the item formatters show:
     * an item's whole trail for {@link LogContext#ITEM}, a player's own steps for {@link LogContext#CLIENT}, and the
     * steps done to them for {@link LogContext#TARGET_CLIENT}. Any other key, or a value that isn't an id, finds
     * nothing.
     */
    public List<ItemTrailStep> trail(String key, String value) {
        final String column = switch (key) {
            case LogContext.ITEM -> "item_uuid";
            case LogContext.CLIENT -> "player_id";
            case LogContext.TARGET_CLIENT -> "other_player_id";
            default -> null;
        };
        final UUID id = parse(value);
        if (column == null || id == null) {
            return List.of();
        }

        return database.getDslContext().resultQuery("""
                        SELECT e.occurred, e.action::text, e.item_uuid::text, e.item_key,
                               e.player_id::text, p.name, e.other_player_id::text, o.name,
                               e.server, e.world, e.x, e.y, e.z, e.container_type, e.detail
                        FROM item_events e
                        LEFT JOIN clients p ON p.uuid = e.player_id::text
                        LEFT JOIN clients o ON o.uuid = e.other_player_id::text
                        WHERE e.realm = {0} AND e.%s = {1}
                        ORDER BY e.occurred DESC, e.id DESC
                        LIMIT {2}""".formatted(column),
                DSL.val(Core.getCurrentRealm().getId()), DSL.val(id), DSL.val(MAX_EVENTS))
                .fetch(ItemEventRepository::toLog);
    }

    /** Puts a row in the context keys the item formatters read. */
    private static ItemTrailStep toLog(Record row) {
        final ItemAction action = ItemAction.valueOf(row.get(1, String.class));
        final HashMap<String, String> context = new HashMap<>();
        context.put(LogContext.ITEM, row.get(2, String.class));
        context.put(LogContext.ITEM_NAME, row.get(3, String.class));
        putPlayer(context, LogContext.CLIENT, LogContext.CLIENT_NAME, row.get(4, String.class), row.get(5, String.class));
        putPlayer(context, LogContext.TARGET_CLIENT, LogContext.TARGET_CLIENT_NAME, row.get(6, String.class),
                row.get(7, String.class));
        putIfPresent(context, LogContext.SERVER, row.get(8, String.class));
        final String world = row.get(9, String.class);
        if (world != null) {
            context.put(LogContext.LOCATION, "(" + world + ", " + row.get(10, Integer.class) + ", "
                    + row.get(11, Integer.class) + ", " + row.get(12, Integer.class) + ")");
        }
        putIfPresent(context, LogContext.BLOCK, row.get(13, String.class));

        final String detail = row.get(14, String.class);
        switch (action) {
            case LOOT_SPAWN -> putIfPresent(context, LogContext.SOURCE, detail);
            case AUCTION_CREATE, AUCTION_BUY -> putIfPresent(context, LogContext.CURRENCY, detail);
            case INVENTORY_MOVE -> {
                putIfPresent(context, LogContext.CURRENT_LOCATION, context.get(LogContext.LOCATION));
                putIfPresent(context, LogContext.NEW_LOCATION, detail);
            }
            case DEATH_PLAYER -> {
                putIfPresent(context, LogContext.VICTIM, context.get(LogContext.CLIENT_NAME));
                putIfPresent(context, LogContext.KILLER, context.get(LogContext.TARGET_CLIENT_NAME));
                putIfPresent(context, LogContext.CONTRIBUTORS, detail);
            }
            default -> {
            }
        }
        return new ItemTrailStep(action.logAction(), row.get(0, OffsetDateTime.class).toInstant().toEpochMilli(), context);
    }

    private static void putPlayer(HashMap<String, String> context, String idKey, String nameKey, @Nullable String id,
                                  @Nullable String name) {
        if (id != null) {
            context.put(idKey, id);
            // A player who never joined has no name to show, so their id stands in
            context.put(nameKey, name != null ? name : id);
        }
    }

    private static void putIfPresent(HashMap<String, String> context, String key, @Nullable String value) {
        if (value != null) {
            context.put(key, value);
        }
    }

    private static @Nullable UUID parse(@Nullable String value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
