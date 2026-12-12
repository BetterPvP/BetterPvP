package me.mykindos.betterpvp.core.scheduler;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A scheduled task runs once its condition holds, then is dropped; one that waits past its expiry is dropped unrun. */
@DisplayName("Scheduled tasks")
class TaskListenerTest {

    private final TaskScheduler scheduler = new TaskScheduler();
    private final TaskListener listener = new TaskListener(scheduler);

    @Test
    @DisplayName("a task runs once its condition holds, and only once")
    void runsWhenReady() {
        final UUID player = UUID.randomUUID();
        final AtomicBoolean ready = new AtomicBoolean();
        final List<UUID> ran = new ArrayList<>();
        scheduler.addTask(new BPVPTask(player, id -> ready.get(), ran::add, 60_000));

        listener.processTasks();
        assertTrue(ran.isEmpty());
        assertEquals(1, scheduler.getTasks().size());

        ready.set(true);
        listener.processTasks();
        listener.processTasks();
        assertEquals(List.of(player), ran);
        assertTrue(scheduler.getTasks().isEmpty());
    }

    @Test
    @DisplayName("a task past its expiry is dropped without running, even if its condition now holds")
    void expires() {
        final List<UUID> ran = new ArrayList<>();
        scheduler.addTask(new BPVPTask(UUID.randomUUID(), id -> true, ran::add, -1));

        listener.processTasks();

        assertTrue(ran.isEmpty());
        assertTrue(scheduler.getTasks().isEmpty());
    }
}
