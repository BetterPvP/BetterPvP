package me.mykindos.betterpvp.core.framework.agones;

import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.FixedConfig;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.role.RoleGate;
import me.mykindos.betterpvp.core.framework.role.ServerRole;
import org.bukkit.Bukkit;
import org.bukkit.event.server.ServerLoadEvent;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

/** The lifecycle's calls, recorded as it makes them, so no answer from a sidecar can arrive late. */
@DisplayName("Reporting the server lifecycle to Agones")
class AgonesLifecycleTest {

    private static final TypedConfig<AgonesConfig> SETTINGS = FixedConfig.of(AgonesConfig.read(new ExtendedYamlConfiguration()));

    private final RecordingSdk sdk = new RecordingSdk();
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of());
        bukkit.when(Bukkit::getMaxPlayers).thenReturn(100);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    @DisplayName("The server goes Ready only once every plugin has loaded")
    void readyOnlyAfterPluginsLoad() {
        final AgonesLifecycle lifecycle = new AgonesLifecycle(sdk, new RoleGate(ServerRole.RESOURCE), SETTINGS);

        lifecycle.heartbeat();
        lifecycle.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.RELOAD));
        assertEquals(List.of(), sdk.take());

        lifecycle.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP));
        assertEquals(List.of("label role=resource", "counter players 0/100", "ready"), sdk.take());

        lifecycle.heartbeat();
        assertEquals(List.of("health"), sdk.take());
    }

    @Test
    @DisplayName("A camp server publishes its camp slots instead of players")
    void campPublishesCampSlots() {
        final AgonesLifecycle lifecycle = new AgonesLifecycle(sdk, new RoleGate(ServerRole.CAMP), SETTINGS);
        lifecycle.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP));
        final List<String> startup = sdk.take();
        assertFalse(startup.stream().anyMatch(call -> call.contains("players")), startup.toString());

        lifecycle.onCampSlotsChanged(new CampSlotsChangedEvent(2, 10));
        assertEquals(List.of("counter camp-slots 2/10"), sdk.take());
    }

    @Test
    @DisplayName("A counter the sidecar did not take is sent again on the next heartbeat")
    void refusedCounterIsSentAgain() {
        final AgonesLifecycle lifecycle = new AgonesLifecycle(sdk, new RoleGate(ServerRole.RESOURCE), SETTINGS);
        sdk.accept = false;
        lifecycle.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP));
        sdk.take();

        sdk.accept = true;
        lifecycle.heartbeat();
        assertEquals(List.of("health", "counter players 0/100"), sdk.take());
        lifecycle.heartbeat();
        assertEquals(List.of("health"), sdk.take());
    }

    @Test
    @DisplayName("Shutdown is reported once")
    void shutdownOnce() {
        final AgonesLifecycle lifecycle = new AgonesLifecycle(sdk, new RoleGate(ServerRole.RESOURCE), SETTINGS);
        lifecycle.shutdown();
        lifecycle.shutdown();
        assertEquals(List.of("shutdown"), sdk.take());
    }

    @Test
    @DisplayName("With no sidecar the client stays off and sends nothing")
    void noSidecarStaysOff() {
        final AgonesSdk off = AgonesSdk.fromEnvironment(Map.of());
        assertFalse(off.isEnabled());
        assertFalse(off.ready().join());

        final AgonesLifecycle lifecycle = new AgonesLifecycle(off, new RoleGate(ServerRole.ALL), SETTINGS);
        lifecycle.onServerLoad(new ServerLoadEvent(ServerLoadEvent.LoadType.STARTUP));
        lifecycle.heartbeat();
        lifecycle.shutdown();
        bukkit.verify(Bukkit::getOnlinePlayers, never());
        bukkit.verify(Bukkit::getMaxPlayers, never());
    }

    @Test
    @DisplayName("A port in the environment turns the client on")
    void portTurnsItOn() {
        assertTrue(AgonesSdk.fromEnvironment(Map.of(AgonesSdk.PORT_VARIABLE, "9358")).isEnabled());
        assertFalse(AgonesSdk.fromEnvironment(Map.of(AgonesSdk.PORT_VARIABLE, " ")).isEnabled());
    }

    /** Answers every call at once and keeps them in the order they were made. */
    private static final class RecordingSdk implements GameServerSdk {

        private final List<String> calls = new ArrayList<>();
        private boolean accept = true;

        List<String> take() {
            final List<String> taken = List.copyOf(calls);
            calls.clear();
            return taken;
        }

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public @NotNull CompletableFuture<Boolean> ready() {
            return record("ready");
        }

        @Override
        public @NotNull CompletableFuture<Boolean> health() {
            return record("health");
        }

        @Override
        public @NotNull CompletableFuture<Boolean> shutdown() {
            return record("shutdown");
        }

        @Override
        public @NotNull CompletableFuture<Boolean> setLabel(@NotNull String key, @NotNull String value) {
            return record("label " + key + "=" + value);
        }

        @Override
        public @NotNull CompletableFuture<Boolean> setCounter(@NotNull String name, long count, long capacity) {
            return record("counter " + name + " " + count + "/" + capacity);
        }

        private CompletableFuture<Boolean> record(String call) {
            calls.add(call);
            return CompletableFuture.completedFuture(accept);
        }
    }
}
