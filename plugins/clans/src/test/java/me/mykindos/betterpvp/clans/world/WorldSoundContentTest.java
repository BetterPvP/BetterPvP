package me.mykindos.betterpvp.clans.world;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.world.sailing.Ocean;
import me.mykindos.betterpvp.core.sound.SoundManager;
import me.mykindos.betterpvp.core.sound.WorldSounds;
import me.mykindos.betterpvp.core.sound.model.AmbientSoundInstance;
import me.mykindos.betterpvp.core.sound.model.AmbientSoundPool;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import me.mykindos.betterpvp.core.sound.model.SoundTrack;
import me.mykindos.betterpvp.core.sound.model.SoundTrackInstance;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;
import me.mykindos.betterpvp.core.world.content.WorldSites;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.datapoints.CuboidRegion;
import me.mykindos.betterpvp.datapoints.Region;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The sounds of the clans worlds")
class WorldSoundContentTest {

    private final SoundManager sounds = mock(SoundManager.class);
    private final List<WorldContentBinding> bindings = new ArrayList<>();
    private final List<SoundTrackInstance> tracks = new ArrayList<>();
    private final List<AmbientSoundInstance> pools = new ArrayList<>();
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        when(sounds.createTrack()).thenAnswer(call -> SoundTrack.builder().soundManager(sounds));
        when(sounds.createAmbientPool()).thenAnswer(call -> AmbientSoundPool.builder().soundManager(sounds));
        doAnswer(call -> tracks.add(call.getArgument(0))).when(sounds).registerTrackInstance(any());
        doAnswer(call -> pools.add(call.getArgument(0))).when(sounds).registerAmbientInstance(any());

        final WorldSites sites = mock(WorldSites.class);
        when(sites.selector("spawn")).thenReturn(WorldSelector.named("spawn"));
        final WorldContentService service = mock(WorldContentService.class);
        final WorldSounds worldSounds = mock(WorldSounds.class);
        doAnswer(call -> {
            call.<Consumer<PlayerMock>>getArgument(2).accept(player);
            return null;
        }).when(worldSounds).add(any(), any(), any());
        new WorldSoundContent(service, mock(Clans.class), sites, worldSounds, sounds).register();

        final ArgumentCaptor<WorldContentBinding> registered = ArgumentCaptor.forClass(WorldContentBinding.class);
        verify(service, times(3)).register(any(), registered.capture());
        bindings.addAll(registered.getAllValues());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Spawn plays its song everywhere, under the music setting")
    void spawn() {
        enter("spawn");

        assertEquals(1, tracks.size());
        assertEquals("betterpvp:music.spawn", tracks.getFirst().getTrack().getLoopSound());
        assertEquals(SoundCategory.MUSIC, tracks.getFirst().getTrack().getCategory());
        assertTrue(tracks.getFirst().getTrack().isShouldLoop());
        assertNull(tracks.getFirst().getLocation());
        assertTrue(pools.isEmpty());
    }

    @Test
    @DisplayName("the staging world plays the ship around the player, under the ambient setting")
    void ship() {
        enter(Ocean.WORLD_PREFIX + "1a2b");

        assertEquals(List.of("betterpvp:ship.ambience"), tracks.stream().map(track -> track.getTrack().getLoopSound()).toList());
        assertEquals(SoundCategory.AMBIENT, tracks.getFirst().getTrack().getCategory());
        assertNull(tracks.getFirst().getLocation());
        assertEquals("betterpvp:ship.creak", pools.getFirst().getPool().getSounds().getFirst().getSoundKey());
    }

    @Test
    @DisplayName("any world with a dock plays water from its middle and gulls around it, 16 blocks past its longest side")
    void dock() {
        final World camp = server.addSimpleWorld("camp-7");
        enter(camp, List.of(new CuboidRegion("dock", new Location(camp, 0, 60, 0), new Location(camp, 64, 70, 20))));

        assertEquals("betterpvp:dock.waves", tracks.getFirst().getTrack().getLoopSound());
        assertEquals(new Location(camp, 32, 60, 10), tracks.getFirst().getLocation());
        assertEquals(3, tracks.getFirst().getTrack().getVolume());
        assertEquals("betterpvp:dock.gull", pools.getFirst().getPool().getSounds().getFirst().getSoundKey());
        assertEquals(Set.of(new Location(camp, 16, 65, 5), new Location(camp, 48, 65, 5),
                        new Location(camp, 16, 65, 15), new Location(camp, 48, 65, 15)),
                pools.stream().map(AmbientSoundInstance::getLocation).collect(Collectors.toSet()));
    }

    @Test
    @DisplayName("a world without a dock is quiet")
    void quiet() {
        enter("camp-7");
        assertTrue(tracks.isEmpty());
        assertTrue(pools.isEmpty());
    }

    private void enter(String world) {
        enter(server.addSimpleWorld(world), List.of());
    }

    private void enter(World world, List<Region> regions) {
        final RegionIndex index = RegionIndex.of(world, regions);
        bindings.stream().filter(binding -> binding.matches(world)).flatMap(binding -> binding.getContent().get().stream())
                .forEach(content -> content.install(world, index, mock(WorldContentScope.class)));
    }
}
