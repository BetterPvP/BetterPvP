package me.mykindos.betterpvp.core.sound;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.events.ClientJoinEvent;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.World;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.jetbrains.annotations.NotNull;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The sounds of a world")
class WorldSoundsTest {

    private final Client client = mock(Client.class);
    private ServerMock server;
    private Hearer player;
    private World spawn;
    private World sea;
    private SoundManager manager;
    private WorldSounds sounds;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        spawn = server.addSimpleWorld("spawn");
        sea = server.addSimpleWorld("sea");
        player = new Hearer(server);
        server.addPlayer(player);
        player.teleport(spawn.getSpawnLocation());

        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clients.search().online(player)).thenReturn(client);
        when(client.getProperty(any(ClientProperty.class))).thenReturn(Optional.empty());
        when(client.getUniqueId()).thenReturn(player.getUniqueId());
        manager = new SoundManager(core, clients);
        sounds = new WorldSounds(manager);
    }

    @AfterEach
    void tearDown() {
        manager.shutdown();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("start for a player who joins there, and for one already there when they are added")
    void startsOnEntering() {
        addSong(spawn, "bpvp:song");
        assertEquals(List.of("play bpvp:song"), heard());

        sounds.onJoin(new ClientJoinEvent(client, player));
        assertEquals(List.of("stop bpvp:song", "play bpvp:song"), heard());
    }

    @Test
    @DisplayName("end when the player leaves for another world, whose own start")
    void changesWithTheWorld() {
        addSong(spawn, "bpvp:song");
        addSong(sea, "bpvp:waves");
        heard();

        player.teleport(sea.getSpawnLocation());
        heard();
        sounds.onChangedWorld(new PlayerChangedWorldEvent(player, spawn));
        sounds.onChangedWorld(new PlayerChangedWorldEvent(player, spawn));

        final List<String> heard = heard();
        assertEquals("play bpvp:waves", heard.getLast());
        assertEquals(0, heard.stream().filter("play bpvp:song"::equals).count());
    }

    @Test
    @DisplayName("end when the world's content is released")
    void release() {
        final Runnable release = addSong(spawn, "bpvp:song");
        heard();

        release.run();
        assertEquals(List.of("stop bpvp:song"), heard());
        sounds.onJoin(new ClientJoinEvent(client, player));
        assertEquals(List.of(), heard());
    }

    @Test
    @DisplayName("leave music from elsewhere alone in a world that has none")
    void musicFromElsewhere() {
        manager.createTrack().loopSound("bpvp:dungeon", 60).build().play(player);
        assertEquals(List.of("play bpvp:dungeon"), heard());

        sounds.onSwitchedOn(new ClientPropertyUpdateEvent(client, ClientProperty.AMBIENT_ENABLED.name(), true, false));
        assertEquals(List.of(), heard());
    }

    @Test
    @DisplayName("start again at once when their setting is switched back on, but not for other settings")
    void switchedOn() {
        addSong(spawn, "bpvp:song");
        heard();

        sounds.onSwitchedOn(new ClientPropertyUpdateEvent(client, ClientProperty.UI_SOUNDS_ENABLED.name(), true, false));
        sounds.onSwitchedOn(new ClientPropertyUpdateEvent(client, ClientProperty.MUSIC_ENABLED.name(), false, true));
        assertEquals(List.of(), heard());

        sounds.onSwitchedOn(new ClientPropertyUpdateEvent(client, ClientProperty.MUSIC_ENABLED.name(), true, false));
        assertEquals(List.of("stop bpvp:song", "play bpvp:song"), heard());
    }

    @Test
    @DisplayName("keep the game's own music out only while a player hears ours")
    void gameMusic() {
        sounds.add(spawn, mock(WorldContentScope.class), listener ->
                manager.createTrack().loopSound("bpvp:waves", 60).category(SoundCategory.AMBIENT).build().play(listener));
        sounds.stopGameMusic();
        assertEquals(0, player.gameMusicStops);

        addSong(spawn, "bpvp:song");
        sounds.stopGameMusic();
        assertEquals(1, player.gameMusicStops);

        when(client.getProperty(ClientProperty.MUSIC_ENABLED)).thenReturn(Optional.of(false));
        sounds.stopGameMusic();
        assertEquals(1, player.gameMusicStops);
    }

    /** Adds a looping song to {@code world}, and gives what releases it. */
    private Runnable addSong(World world, String key) {
        final WorldContentScope scope = mock(WorldContentScope.class);
        sounds.add(world, scope, listener -> manager.createTrack().loopSound(key, 60).build().play(listener));
        final ArgumentCaptor<Runnable> release = ArgumentCaptor.forClass(Runnable.class);
        verify(scope).onRelease(release.capture());
        return release.getValue();
    }

    private List<String> heard() {
        server.getScheduler().performOneTick();
        final List<String> heard = List.copyOf(player.heard);
        player.heard.clear();
        return heard;
    }

    /** A player who remembers what they were told to play and stop, in order. */
    private static final class Hearer extends PlayerMock {
        private final List<String> heard = new ArrayList<>();
        private int gameMusicStops;

        private Hearer(ServerMock server) {
            super(server, "Hearer");
        }

        @Override
        public void playSound(@NotNull Sound sound, @NotNull Sound.Emitter emitter) {
            assertEquals(Sound.Emitter.self(), emitter);
            heard.add("play " + sound.name().asString());
        }

        @Override
        public void stopSound(@NotNull Sound sound) {
            final Key name = sound.name();
            heard.add("stop " + name.asString());
        }

        @Override
        public void stopSound(@NotNull SoundStop stop) {
            assertEquals(SoundStop.source(Sound.Source.MUSIC), stop);
            gameMusicStops++;
        }
    }
}
