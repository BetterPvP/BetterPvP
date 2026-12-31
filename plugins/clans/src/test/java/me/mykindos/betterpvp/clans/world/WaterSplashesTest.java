package me.mykindos.betterpvp.clans.world;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.ship.Berth;
import me.mykindos.betterpvp.clans.world.ship.ShipService;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The sea is 48 blocks square with its surface at y 62. A quay fills it from z 10 on, up to y 64, a post stands at
 * (0, -4), and a pier covers the water from x 8 on. The dock is a box around the origin.
 */
@DisplayName("Splashes in the water around docks and ships")
class WaterSplashesTest {

    private static final int SURFACE = 62;

    private final ShipService ships = mock(ShipService.class);
    private final SoundManager sounds = mock(SoundManager.class);
    private final WorldContentService service = mock(WorldContentService.class);
    private final WorldContentScope scope = mock(WorldContentScope.class);
    private final WaterSplashes splashes = new WaterSplashes(service, mock(Clans.class), ships, sounds);
    private World world;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        final ServerMock server = MockBukkit.mock();
        world = server.addSimpleWorld("island");
        for (int x = -24; x < 24; x++) {
            for (int z = -24; z < 24; z++) {
                for (int y = SURFACE - 1; y < 74; y++) {
                    world.getBlockAt(x, y, z).setType(blockAt(x, y, z));
                }
            }
        }
        for (int x = -2; x < 2; x++) {
            for (int z = -2; z < 2; z++) {
                world.loadChunk(x, z);
            }
        }
        player = server.addPlayer();
        player.teleport(new Location(world, 0, 65, 11));
        splashes.register();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("they appear on open water only, against the quay and the post too, each with a sound")
    void dock() {
        install(List.of(dockArea()));

        final Map<String, Integer> seen = splashFor(600);

        final Set<String> kinds = new HashSet<>(seen.keySet());
        assertEquals(Set.of("plop", "rings", "crown", "plunge", "slap", "foam", "wash", "post"), kinds);
        final int total = seen.values().stream().mapToInt(Integer::intValue).sum();
        verify(sounds, times(total)).playAt(any(), any(), eq(SoundCategory.AMBIENT));
    }

    @Test
    @DisplayName("each plays its frames, two ticks apart, and is gone")
    void ends() {
        install(List.of(dockArea()));
        for (int time = 0; time < 200 && displays().isEmpty(); time++) {
            splashes.splash();
        }
        final ItemDisplay display = displays().iterator().next();
        final SplashKind kind = SplashKind.valueOf(kindOf(display).toUpperCase());

        for (int frame = 1; frame < kind.getFrames(); frame++) {
            splashes.animate();
            assertEquals(List.of((float) frame), display.getItemStack().getItemMeta().getCustomModelDataComponent().getFloats());
        }
        for (int frame = 0; frame < kind.getFrames() * (kind.getLoops() - 1) + 1; frame++) {
            assertTrue(display.isValid());
            splashes.animate();
        }
        assertFalse(display.isValid());
    }

    @Test
    @DisplayName("without a dock region they are around the ships, such as the one at sea")
    void ship() {
        final Location deck = new Location(world, 0, 65, 0);
        when(ships.berths(world)).thenReturn(List.of(
                new Berth("empty", "island", "", deck, deck, null, 8),
                new Berth("sea", "island", "galleon", deck, deck, new BoundingBox(-3, 60, -3, 3, 72, 3), 8)));
        install(List.of());

        assertFalse(splashFor(60).isEmpty());
    }

    @Test
    @DisplayName("a world with neither has none, and nor has one with nobody near")
    void none() {
        install(List.of());
        assertTrue(splashFor(20).isEmpty());

        install(List.of(dockArea()));
        player.teleport(new Location(world, 200, 65, 200));
        assertTrue(splashFor(20).isEmpty());
    }

    @Test
    @DisplayName("they end with their world")
    void released() {
        install(List.of(dockArea()));
        for (int time = 0; time < 200 && displays().isEmpty(); time++) {
            splashes.splash();
        }
        final ArgumentCaptor<Runnable> release = ArgumentCaptor.forClass(Runnable.class);
        verify(scope).onRelease(release.capture());

        release.getValue().run();

        assertTrue(displays().isEmpty());
        assertTrue(splashFor(20).isEmpty());
    }

    /** Runs for a number of half seconds, checking where each splash is, and counts them by kind. */
    private @NotNull Map<String, Integer> splashFor(int halfSeconds) {
        final Map<String, Integer> seen = new HashMap<>();
        final Set<UUID> known = new HashSet<>();
        for (int i = 0; i < halfSeconds; i++) {
            splashes.splash();
            for (ItemDisplay display : displays()) {
                if (known.add(display.getUniqueId())) {
                    final String kind = kindOf(display);
                    seen.merge(kind, 1, Integer::sum);
                    assertStandsWhereItShould(kind, display.getLocation());
                }
            }
            for (int tick = 0; tick < 5; tick++) {
                splashes.animate();
            }
        }
        return seen;
    }

    private void assertStandsWhereItShould(@NotNull String kind, @NotNull Location at) {
        assertEquals(SURFACE + 8 / 9.0, at.getY(), 1e-6);
        switch (kind) {
            case "post" -> assertEquals(new Location(world, 0.5, 0, -3.5).toVector(), at.toVector().setY(0));
            case "slap", "foam", "wash" -> {
                assertEquals(10, at.getZ(), 1e-6, "at the foot of the quay");
                assertEquals(0, at.getYaw(), 1e-3, "looking at the quay");
            }
            default -> {
                assertEquals(Material.WATER, at.getBlock().getType());
                assertTrue(at.getX() < 8, "none under the pier");
            }
        }
    }

    private static @NotNull Material blockAt(int x, int y, int z) {
        if (z >= 10 && y <= 64 || x == 0 && z == -4 && y <= 64 || x >= 8 && y == 64) {
            return Material.OAK_PLANKS;
        }
        return y <= SURFACE ? Material.WATER : Material.AIR;
    }

    private @NotNull CuboidRegion dockArea() {
        return new CuboidRegion("dock", new Location(world, -4, 60, -8), new Location(world, 4, 70, 14));
    }

    private void install(@NotNull Collection<? extends Region> regions) {
        final ArgumentCaptor<WorldContentBinding> binding = ArgumentCaptor.forClass(WorldContentBinding.class);
        verify(service).register(any(), binding.capture());
        binding.getValue().getContent().get()
                .forEach(content -> content.install(world, RegionIndex.of(world, regions), scope));
    }

    private @NotNull Collection<ItemDisplay> displays() {
        return world.getEntitiesByClass(ItemDisplay.class);
    }

    private static @NotNull String kindOf(@NotNull ItemDisplay display) {
        final NamespacedKey model = display.getItemStack().getItemMeta().getItemModel();
        return model.getKey().substring("effect/splash/".length());
    }
}
