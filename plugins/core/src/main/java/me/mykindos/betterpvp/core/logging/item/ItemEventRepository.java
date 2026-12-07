package me.mykindos.betterpvp.core.logging.item;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.database.Database;
import org.jooq.Field;
import org.jooq.InsertValuesStepN;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Writes {@code item_events}. Every method blocks, so call them off the main thread.
 */
@Singleton
public class ItemEventRepository {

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

    @Inject
    ItemEventRepository(Database database) {
        this.database = database;
    }

    /** Stores the events. */
    public void insert(List<ItemEvent> events) {
        for (int from = 0; from < events.size(); from += INSERT_CHUNK) {
            InsertValuesStepN<Record> insert = database.getDslContext().insertInto(ITEM_EVENTS, List.of(OCCURRED, REALM,
                    ITEM, ITEM_KEY, ACTION, PLAYER, OTHER_PLAYER, SERVER, WORLD, X, Y, Z, CONTAINER, DETAIL));
            for (ItemEvent event : events.subList(from, Math.min(events.size(), from + INSERT_CHUNK))) {
                insert = insert.values(event.occurred().atOffset(ZoneOffset.UTC), event.realm(), event.item(),
                        event.itemKey(), DSL.field("{0}::item_action", String.class, DSL.val(event.action().name())),
                        event.player(), event.otherPlayer(), event.server(), event.world(), event.x(), event.y(),
                        event.z(), event.containerType(), event.detail());
            }
            insert.execute();
        }
    }
}
