package me.mykindos.betterpvp.core.logging.item;

import me.mykindos.betterpvp.core.item.ItemRegistry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A real {@link ItemTrail} whose steps are kept in memory instead of {@code item_events}, so a test can build the
 * classes that record steps and check what they recorded.
 */
public final class RecordedItemTrail {

    private final List<ItemEvent> stored = new CopyOnWriteArrayList<>();
    private final ItemTrail trail;

    /** Steps started from an item instance take their key from {@code registry}. */
    public RecordedItemTrail(ItemRegistry registry) {
        this.trail = new ItemTrail(new ItemEventRepository(null, null) {
            @Override
            public void insert(List<ItemEvent> events) {
                stored.addAll(events);
            }
        }, registry);
    }

    /** The trail to hand to the class under test. */
    public ItemTrail trail() {
        return trail;
    }

    /** Every step recorded so far, in order. */
    public List<ItemEvent> steps() {
        trail.flush();
        return List.copyOf(stored);
    }
}
