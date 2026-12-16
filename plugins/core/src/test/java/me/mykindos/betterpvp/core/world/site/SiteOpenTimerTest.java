package me.mykindos.betterpvp.core.world.site;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.StringReader;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Timing instance opens by stage")
class SiteOpenTimerTest {

    private static final SiteKey KEY = SiteKey.of("camp", 7);

    private final AtomicLong now = new AtomicLong();
    private final MeterRegistry meters = new SimpleMeterRegistry();
    private final SiteOpenTimer timer = new SiteOpenTimer(() -> meters, now::get);

    @Test
    @DisplayName("an open is split into prepare, world and the content installed during its load event")
    void splitsAnOpenIntoStages() {
        final SiteOpenTimer.Open open = timer.begin(KEY, "camps/7");
        at(10);
        open.prepared();
        at(15);
        timer.loadStarted("camps/7");
        at(40);
        timer.loadFinished("camps/7");
        at(50);
        open.finished(true);

        assertEquals(10, millis("prepare"));
        assertEquals(15, millis("world"));
        assertEquals(25, millis("content"));
    }

    @Test
    @DisplayName("a failed open records nothing")
    void aFailedOpenIsNotRecorded() {
        final SiteOpenTimer.Open open = timer.begin(KEY, "camps/7");
        open.prepared();
        open.finished(false);

        assertNull(meters.find("bpvp.site.open").timer());
    }

    @Test
    @DisplayName("loading a world nothing is opening is not timed")
    void otherWorldsAreIgnored() {
        timer.loadStarted("world");
        timer.loadFinished("world");
        final SiteOpenTimer.Open open = timer.begin(KEY, "camps/7");
        open.prepared();
        open.finished(true);

        assertEquals(0, millis("content"));
    }

    @Test
    @DisplayName("without metrics being served an open is still logged and nothing fails")
    void worksWithoutMetrics() {
        final SiteOpenTimer unserved = new SiteOpenTimer(() -> null, now::get);
        final SiteOpenTimer.Open open = unserved.begin(KEY, "camps/7");
        open.prepared();
        open.finished(true);
    }

    @Test
    @DisplayName("provisioning an instance records each stage, with its world's load event counted as content")
    void provisioningIsTimed() {
        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
            final SiteRegistry registry = new SiteRegistry(mock(Core.class));
            registry.load(YamlConfiguration.loadConfiguration(new StringReader("""
                    isle:
                      world:
                        clone: "templates/isle"
                      lifecycle: ON_DEMAND
                      admission: party
                    """)));
            final SiteWorlds worlds = mock(SiteWorlds.class);
            final SiteInstances instances = new SiteInstances(registry, worlds, mock(SiteInstanceStore.class),
                    mock(SiteRecovery.class), new SiteOwners(), timer, new RoleGate(ServerRole.ALL));
            when(worlds.worldNameFor(any(), any(), any())).thenReturn("worlds/isle/1");
            when(worlds.open(any(), anyString(), any())).thenAnswer(call -> {
                final World world = mock(World.class);
                when(world.getName()).thenReturn(call.getArgument(1));
                at(5);
                instances.onWorldLoadStart(new WorldLoadEvent(world));
                at(25);
                instances.onWorldLoadEnd(new WorldLoadEvent(world));
                return CompletableFuture.completedFuture(world);
            });

            instances.locate(SiteKey.of("isle"), Party.solo(UUID.randomUUID())).join();

            assertEquals(20, TimeUnit.NANOSECONDS.toMillis((long) meters.get("bpvp.site.open")
                    .tags("site", "isle", "stage", "content").timer().totalTime(TimeUnit.NANOSECONDS)));
        }
    }

    private void at(long millis) {
        now.set(TimeUnit.MILLISECONDS.toNanos(millis));
    }

    private long millis(@NotNull String stage) {
        final Timer recorded = meters.get("bpvp.site.open").tags("site", "camp", "stage", stage).timer();
        assertEquals(1, recorded.count());
        return (long) recorded.totalTime(TimeUnit.MILLISECONDS);
    }
}
