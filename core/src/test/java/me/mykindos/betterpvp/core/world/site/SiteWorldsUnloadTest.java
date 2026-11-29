package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Unloading a slime world finishes on the main thread, so what follows it, such as a sync event, may run there. */
class SiteWorldsUnloadTest {

    private static final String CAMP = "camps/7";

    /** Tasks handed to the main thread, run when the test says the server ticks. */
    private final Queue<Runnable> mainThread = new ConcurrentLinkedQueue<>();
    private final SlimeWorlds slime = mock(SlimeWorlds.class);
    private MockedStatic<Bukkit> bukkit;
    private SiteWorlds worlds;

    @BeforeEach
    void setUp() {
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        final BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTask(any(Plugin.class), any(Runnable.class))).thenAnswer(call -> {
            mainThread.add(call.getArgument(1));
            return null;
        });
        final World world = mock(World.class);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(() -> Bukkit.getWorld(CAMP)).thenReturn(world);
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(mock(World.class)));
        when(slime.isOpen(CAMP)).thenReturn(true);
        worlds = new SiteWorlds(core, slime);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    void aSlimeWorldClosedOffTheMainThreadFinishesItsUnloadOnTheMainThread() throws Exception {
        final CompletableFuture<Void> closed = new CompletableFuture<>();
        when(slime.close(CAMP)).thenReturn(closed);

        final CompletableFuture<Void> unloaded = worlds.unload(CAMP);
        tick();

        // The slime folder is written and removed on an async thread
        final Thread async = new Thread(() -> closed.complete(null));
        async.start();
        async.join();
        assertFalse(unloaded.isDone(), "the unload finished off the main thread");

        tick();
        assertTrue(unloaded.isDone());
    }

    private void tick() {
        Runnable task;
        while ((task = mainThread.poll()) != null) {
            task.run();
        }
    }
}
