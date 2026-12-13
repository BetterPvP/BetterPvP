package me.mykindos.betterpvp.core.tracking.command;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.tracking.PlayerActivityService;
import me.mykindos.betterpvp.core.tracking.TestActivity;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

@DisplayName("The heatmap commands")
class HeatmapCommandTest {

    private final PlayerActivityService service = TestActivity.service();
    private PlayerMock admin;
    private ServerMock server;
    private WorldMock main;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        main = server.addSimpleWorld(BPvPWorld.MAIN_WORLD_NAME);
        admin = server.addPlayer();
        admin.teleport(at(5, 5));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private Location at(int x, int z) {
        return new Location(main, x, 64, z);
    }

    @Test
    @DisplayName("top says when there's no snapshot or no activity, and otherwise lists the hottest cells")
    void top() {
        final HeatmapCommand.TopSubCommand top = new HeatmapCommand.TopSubCommand(service);

        top.execute(admin, mock(Client.class));
        service.refreshSnapshot(Map.of());
        top.execute(admin, mock(Client.class));
        assertEquals(2, messages().size());

        for (int i = 0; i < 3; i++) {
            service.recordKill(at(i * 16, 0));
        }
        service.refreshSnapshot(Map.of());
        top.execute(admin, mock(Client.class), "2");
        assertEquals(3, messages().size(), "a header and two cells");

        top.execute(admin, mock(Client.class), "lots");
        assertEquals(4, messages().size(), "a header and the three cells, under the default limit");
    }

    @Test
    @DisplayName("here describes the admin's cell, or says it is empty")
    void here() {
        final HeatmapCommand.HereSubCommand here = new HeatmapCommand.HereSubCommand(service);

        here.execute(admin, mock(Client.class));
        assertEquals(2, messages().size());

        service.recordKill(admin.getLocation());
        here.execute(admin, mock(Client.class));
        assertEquals(2, messages().size());
    }

    @Test
    @DisplayName("the command shows its usage")
    void usage() {
        final HeatmapCommand heatmap = new HeatmapCommand(new HeatmapCommand.TopSubCommand(service),
                new HeatmapCommand.HereSubCommand(service));

        heatmap.execute(admin, mock(Client.class));

        assertEquals(1, messages().size());
        assertEquals("heatmap", heatmap.getName());
    }

    private List<String> messages() {
        final List<String> said = new ArrayList<>();
        String next;
        while ((next = admin.nextMessage()) != null) {
            said.add(next);
        }
        return said;
    }
}
