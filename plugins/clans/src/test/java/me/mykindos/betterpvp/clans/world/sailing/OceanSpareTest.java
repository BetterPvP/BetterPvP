package me.mykindos.betterpvp.clans.world.sailing;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteWorlds;
import me.mykindos.betterpvp.core.world.site.WorldSource;
import org.bukkit.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Keeping one spare voyage world ready")
class OceanSpareTest {

    /** Every world asked for, by name, each opened only when the test says so. */
    private final Map<String, CompletableFuture<World>> opening = new LinkedHashMap<>();

    private Ocean ocean;

    @BeforeEach
    void setUp() {
        final SiteWorlds worlds = mock(SiteWorlds.class);
        when(worlds.open(any(WorldSource.class), anyString())).thenAnswer(call ->
                opening.computeIfAbsent(call.getArgument(1, String.class), unused -> new CompletableFuture<>()));

        @SuppressWarnings("unchecked")
        final TypedConfig<VoyageConfig> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(new VoyageConfig("templates/islands/ocean", 3));

        ocean = new Ocean(worlds, mock(SiteInstances.class), mock(ShipService.class), mock(WorldContentService.class),
                mock(Clans.class), mock(ClientManager.class), mock(VoyageCues.class), config);
    }

    @Test
    @DisplayName("two voyages starting together prepare one spare between them")
    void twoClaimsPrepareOneSpare() {
        ocean.claim();
        ocean.claim();
        final List<String> crossings = List.copyOf(opening.keySet());
        crossings.forEach(this::open);

        assertEquals(3, opening.size(), "one world for each voyage and a single spare");

        final String spare = List.copyOf(opening.keySet()).getLast();
        open(spare);
        ocean.claim();
        assertEquals(spare, List.copyOf(opening.keySet()).get(2), "the next voyage takes the spare that was made");
    }

    private void open(String name) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        opening.get(name).complete(world);
    }
}
