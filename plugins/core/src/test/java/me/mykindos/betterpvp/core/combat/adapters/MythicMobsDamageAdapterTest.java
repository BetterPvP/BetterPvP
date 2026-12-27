package me.mykindos.betterpvp.core.combat.adapters;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.ActiveMob;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.events.ServerStartEvent;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The plugin is a mock that isn't enabled, so tasks it schedules run at once. */
@DisplayName("MythicMobs when a server starts")
class MythicMobsDamageAdapterTest {

    private final MockedStatic<MythicBukkit> mythic = mockStatic(MythicBukkit.class, RETURNS_DEEP_STUBS);
    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final MythicMobsDamageAdapter adapter = new MythicMobsDamageAdapter(mock(Core.class));

    @AfterEach
    void close() {
        bukkit.close();
        mythic.close();
    }

    @Test
    @DisplayName("the mobs a map brings along are removed")
    void removesSavedMobs() {
        final List<ActiveMob> mobs = List.of(mock(ActiveMob.class, RETURNS_DEEP_STUBS), mock(ActiveMob.class, RETURNS_DEEP_STUBS));
        final List<ActiveMob> registry = new ArrayList<>(mobs);
        when(MythicBukkit.inst().getMobManager().getMobRegistry().values()).thenReturn(registry);

        adapter.onServerStart(new ServerStartEvent());

        for (ActiveMob mob : mobs) {
            verify(mob.getEntity()).remove();
            verify(mob).setDespawned();
        }
        assertTrue(registry.isEmpty());
    }

    @Test
    @DisplayName("no command loads its files a second time, which would keep both copies in memory")
    void loadsOnce() {
        final Server server = mock(Server.class);
        bukkit.when(Bukkit::getServer).thenReturn(server);

        adapter.onServerStart(new ServerStartEvent());

        verify(server, never()).dispatchCommand(any(), any());
        bukkit.verify(() -> Bukkit.dispatchCommand(any(), any()), never());
    }
}
