package me.mykindos.betterpvp.core.sound;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.sound.model.AmbientSoundInstance;
import me.mykindos.betterpvp.core.sound.model.AmbientSoundPool;
import me.mykindos.betterpvp.core.sound.model.SoundCategory;
import me.mykindos.betterpvp.core.sound.model.SoundDefinition;
import me.mykindos.betterpvp.core.sound.model.SoundTrack;
import me.mykindos.betterpvp.core.sound.model.SoundTrackInstance;
import me.mykindos.betterpvp.core.sound.playback.AmbientPlaybackHandler;
import me.mykindos.betterpvp.core.sound.playback.SoundPlayer;
import me.mykindos.betterpvp.core.sound.playback.TrackPlaybackHandler;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The sound system")
class SoundSystemTest {

    private final SoundPlayer player = mock(SoundPlayer.class);
    private final ScheduledExecutorService scheduler = mock(ScheduledExecutorService.class);
    /** What the sound system scheduled, with its delay in seconds, run by the test one at a time. */
    private final Deque<Runnable> pending = new ArrayDeque<>();
    private final Deque<Long> delays = new ArrayDeque<>();
    private ServerMock server;
    private PlayerMock listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        listener = server.addPlayer();
        when(scheduler.schedule(any(Runnable.class), anyLong(), eq(TimeUnit.SECONDS))).thenAnswer(invocation -> {
            pending.add(invocation.getArgument(0));
            delays.add(invocation.getArgument(1));
            return mock(ScheduledFuture.class);
        });
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private long runNext() {
        final long delay = delays.removeFirst();
        pending.removeFirst().run();
        return delay;
    }

    @Nested
    @DisplayName("a music track")
    class Tracks {

        private final TrackPlaybackHandler.TrackCleanupCallback done = mock(TrackPlaybackHandler.TrackCleanupCallback.class);
        private final TrackPlaybackHandler handler = new TrackPlaybackHandler(player, scheduler, done);

        @Test
        @DisplayName("plays its intro, then loops its loop sound, each after the one before has run its length")
        void introThenLoop() {
            final SoundTrackInstance instance = instance(SoundTrack.builder()
                    .introSound("bpvp:intro", 4).loopSound("bpvp:loop", 20).volume(0.5f).pitch(1.5f).build());

            handler.startPlayback(instance);
            verify(player).playSound(instance.getPlayerIds(), "bpvp:intro", 0.5f, 1.5f, SoundCategory.MUSIC, null);

            assertEquals(4, runNext());
            assertEquals(SoundTrackInstance.TrackPhase.LOOP, instance.getCurrentPhase().get());
            verify(player).playSound(instance.getPlayerIds(), "bpvp:loop", 0.5f, 1.5f, SoundCategory.MUSIC, null);

            assertEquals(20, runNext());
            verify(player, times(2)).playSound(any(), eq("bpvp:loop"), anyFloat(), anyFloat(), any(), any());
            assertEquals(1, pending.size());
        }

        @Test
        @DisplayName("without an intro it starts straight on the loop")
        void noIntro() {
            final SoundTrackInstance instance = instance(SoundTrack.builder().loopSound("bpvp:loop", 20).build());

            handler.startPlayback(instance);

            verify(player).playSound(any(), eq("bpvp:loop"), anyFloat(), anyFloat(), any(), any());
            assertEquals(SoundTrackInstance.TrackPhase.LOOP, instance.getCurrentPhase().get());
        }

        @Test
        @DisplayName("a triggered finale plays when the current loop ends, then the track stops")
        void finale() {
            final SoundTrackInstance instance = instance(SoundTrack.builder()
                    .loopSound("bpvp:loop", 20).finaleSound("bpvp:finale", 8).build());
            handler.startPlayback(instance);

            instance.triggerFinale();
            runNext();

            verify(player).playSound(any(), eq("bpvp:finale"), anyFloat(), anyFloat(), any(), any());
            assertEquals(SoundTrackInstance.TrackPhase.FINALE, instance.getCurrentPhase().get());
            assertEquals(8, runNext());
            assertTrue(instance.isStopped());
            verify(done).onTrackComplete(instance);
        }

        @Test
        @DisplayName("a triggered finale with no finale sound just stops the track")
        void finaleWithoutASound() {
            final SoundTrackInstance instance = instance(SoundTrack.builder().loopSound("bpvp:loop", 20).build());
            handler.startPlayback(instance);

            instance.triggerFinale();
            runNext();

            assertTrue(instance.isStopped());
            assertEquals(SoundTrackInstance.TrackPhase.STOPPED, instance.getCurrentPhase().get());
            verify(done).onTrackComplete(instance);
        }

        @Test
        @DisplayName("a single sound plays once and stops when it ends")
        void singleSound() {
            final SoundTrackInstance instance = instance(SoundTrack.builder().singleSound("bpvp:jingle", 3).build());
            handler.startPlayback(instance);

            assertEquals(3, runNext());

            assertTrue(instance.isStopped());
            verify(done).onTrackComplete(instance);
            verify(player, times(1)).playSound(any(), anyString(), anyFloat(), anyFloat(), any(), any());
        }

        @Test
        @DisplayName("a stopped track plays nothing more, and can't be given a finale")
        void stopped() {
            final SoundTrackInstance instance = instance(SoundTrack.builder()
                    .introSound("bpvp:intro", 4).loopSound("bpvp:loop", 20).build());
            handler.startPlayback(instance);

            instance.stop();
            instance.triggerFinale();
            runNext();
            handler.startPlayback(instance);

            assertFalse(instance.isFinaleTriggered());
            verify(player, never()).playSound(any(), eq("bpvp:loop"), anyFloat(), anyFloat(), any(), any());
        }

        @Test
        @DisplayName("a track needs a loop sound, and defaults to looping at full volume and pitch")
        void builder() {
            assertThrows(IllegalStateException.class, () -> SoundTrack.builder().introSound("bpvp:intro").build());

            final SoundTrack track = SoundTrack.builder().loopSound("bpvp:loop").introSound("bpvp:intro")
                    .finaleSound("bpvp:finale").build();
            assertTrue(track.isShouldLoop());
            assertEquals(1.0f, track.getVolume());
            assertEquals(5, track.getIntroDuration());
            assertEquals(30, track.getLoopDuration());
            assertEquals(10, track.getFinaleDuration());
            assertFalse(SoundTrack.builder().singleLoopingSound("bpvp:a", 2).loop(false).build().isShouldLoop());
        }

        private SoundTrackInstance instance(SoundTrack track) {
            return new SoundTrackInstance(track, Set.of(listener), null);
        }
    }

    @Nested
    @DisplayName("an ambient pool")
    class Ambient {

        private final AmbientPlaybackHandler handler = new AmbientPlaybackHandler(player, scheduler);

        @Test
        @DisplayName("plays one of its sounds after a wait within its interval, again and again")
        void playsAtIntervals() {
            final AmbientSoundPool pool = AmbientSoundPool.builder().addSound("bpvp:bird", 0.4f, 1.2f)
                    .interval(10, 15).build();
            final Location grove = new Location(server.addSimpleWorld("grove"), 1, 64, 1);
            final AmbientSoundInstance instance = new AmbientSoundInstance(pool, Set.of(listener), grove);

            handler.startPlayback(instance);
            final long wait = runNext();

            assertTrue(wait >= 10 && wait <= 15, "waited " + wait);
            final ArgumentCaptor<SoundDefinition> sound = ArgumentCaptor.forClass(SoundDefinition.class);
            verify(player).playSound(eq(instance.getPlayerIds()), sound.capture(), eq(SoundCategory.AMBIENT), eq(grove));
            assertEquals("bpvp:bird", sound.getValue().getSoundKey());
            assertEquals(0.4f, sound.getValue().getVolume());
            assertEquals(1, pending.size());
            assertTrue(instance.isLocationBased());
        }

        @Test
        @DisplayName("a paused pool stays quiet but keeps its timer, and a stopped one ends")
        void pauseAndStop() {
            final AmbientSoundInstance instance = new AmbientSoundInstance(
                    AmbientSoundPool.builder().addSound("bpvp:wind").build(), Set.of(listener), null);
            handler.startPlayback(instance);

            instance.pause();
            runNext();
            verify(player, never()).playSound(any(), any(SoundDefinition.class), any(), any());
            assertEquals(1, pending.size());

            instance.resume();
            runNext();
            verify(player).playSound(any(), any(SoundDefinition.class), any(), any());

            instance.stop();
            instance.resume();
            runNext();
            assertTrue(pending.isEmpty());
            assertTrue(instance.isStopped());
        }

        @Test
        @DisplayName("a pool needs a sound and a sensible interval, defaulting to 20 to 60 seconds")
        void builder() {
            assertThrows(IllegalStateException.class, () -> AmbientSoundPool.builder().build());
            assertThrows(IllegalStateException.class, () -> AmbientSoundPool.builder().addSound("a").interval(10, 5).build());
            assertThrows(IllegalStateException.class, () -> AmbientSoundPool.builder().addSound("a").interval(0, 5).build());

            final AmbientSoundPool pool = AmbientSoundPool.builder().addSound("bpvp:a").build();
            assertEquals(20, pool.getMinInterval());
            assertEquals(60, pool.getMaxInterval());
            assertEquals("bpvp:a", pool.getRandomSound().getSoundKey());
        }
    }

    @Nested
    @DisplayName("playing to players")
    class Playing {

        private final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        private final Client client = mock(Client.class);
        private SoundPlayer real;

        @BeforeEach
        void player() {
            final Core core = coreStub();
            when(clients.search().online(listener)).thenReturn(client);
            when(client.getProperty(any(ClientProperty.class))).thenReturn(Optional.empty());
            real = new SoundPlayer(core, clients);
        }

        @Test
        @DisplayName("players hear a sound on the next tick, where it was played when it has a place")
        void plays() {
            final Location stage = new Location(listener.getWorld(), 7, 70, 7);

            real.playSound(Set.of(listener.getUniqueId()), "bpvp:song", 0.8f, 1f, SoundCategory.MUSIC, stage);
            real.playSound(Set.of(listener.getUniqueId(), UUID.randomUUID()), new SoundDefinition("bpvp:click"),
                    SoundCategory.UI, null);
            assertTrue(listener.getHeardSounds().isEmpty());

            server.getScheduler().performOneTick();

            assertEquals(2, listener.getHeardSounds().size());
            assertEquals("bpvp:song", listener.getHeardSounds().get(0).getSound());
            assertEquals(7, listener.getHeardSounds().get(0).getLocation().getBlockX());
        }

        @Test
        @DisplayName("a sound played at a place reaches only players near it, further the louder it is")
        void playsAtAPlace() {
            final SoundManager manager = new SoundManager(coreStub(), clients);
            final Location site = listener.getLocation().add(24, 0, 0);

            manager.playAt(site, new SoundDefinition("bpvp:hammer", 1, 1), SoundCategory.AMBIENT);
            server.getScheduler().performOneTick();
            assertTrue(listener.getHeardSounds().isEmpty());

            manager.playAt(site, new SoundDefinition("bpvp:hammer", 2, 1), SoundCategory.AMBIENT);
            server.getScheduler().performOneTick();
            assertEquals(1, listener.getHeardSounds().size());
            assertEquals(site.getBlockX(), listener.getHeardSounds().getFirst().getLocation().getBlockX());
            manager.shutdown();
        }

        @Test
        @DisplayName("a player who has switched a category off doesn't hear it")
        void mutedCategory() {
            when(client.getProperty(ClientProperty.AMBIENT_ENABLED)).thenReturn(Optional.of(false));

            real.playSound(Set.of(listener.getUniqueId()), new SoundDefinition("bpvp:bird"), SoundCategory.AMBIENT, null);
            real.playSound(Set.of(listener.getUniqueId()), "bpvp:song", 1f, 1f, SoundCategory.MUSIC, null);
            server.getScheduler().performOneTick();

            assertEquals(1, listener.getHeardSounds().size());
            assertEquals("bpvp:song", listener.getHeardSounds().getFirst().getSound());
        }
    }

    @Nested
    @DisplayName("the sound manager")
    class Manager {

        private SoundManager manager;

        @BeforeEach
        void manager() {
            manager = new SoundManager(coreStub(), mock(ClientManager.class, RETURNS_DEEP_STUBS));
        }

        @AfterEach
        void shutdown() {
            manager.shutdown();
        }

        @Test
        @DisplayName("tracks and pools it builds start when played, and stop once their last player leaves")
        void lifecycle() {
            final PlayerMock other = server.addPlayer();
            final SoundTrackInstance track = manager.createTrack().introSound("bpvp:intro", 60)
                    .loopSound("bpvp:loop", 60).build().play(listener, other);
            final AmbientSoundInstance ambient = manager.createAmbientPool().addSound("bpvp:wind")
                    .interval(60, 60).build().start(listener);
            assertNotNull(track.getCurrentTask());

            manager.cleanupPlayer(listener.getUniqueId());
            assertFalse(track.isStopped());
            assertTrue(ambient.isStopped());

            manager.cleanupPlayer(other.getUniqueId());
            assertTrue(track.isStopped());
        }

        @Test
        @DisplayName("switching music off stops every part of the player's tracks, and ambient off stops their pools' sounds")
        void stopsByCategory() {
            final Hearer hearer = new Hearer(server);
            server.addPlayer(hearer);
            manager.createTrack().introSound("bpvp:intro", 60).loopSound("bpvp:loop", 60)
                    .finaleSound("bpvp:finale", 60).build().play(hearer);
            manager.createTrack().loopSound("bpvp:quiet", 60).build().play(hearer);
            manager.createTrack().loopSound("bpvp:waves", 60).category(SoundCategory.AMBIENT).build().play(hearer);
            manager.createAmbientPool().addSound("bpvp:wind").addSound("bpvp:birds").interval(60, 60).build()
                    .start(hearer);

            manager.stopSoundsForPlayer(hearer, SoundCategory.MUSIC);
            server.getScheduler().performOneTick();
            assertEquals(List.of("bpvp:intro", "bpvp:loop", "bpvp:finale", "bpvp:quiet"), hearer.stopped);

            hearer.stopped.clear();
            manager.stopSoundsForPlayer(hearer, SoundCategory.AMBIENT);
            manager.stopSoundsForPlayer(hearer, SoundCategory.UI);
            manager.stopSoundsForPlayer(listener, SoundCategory.MUSIC);
            manager.stopSoundsForPlayer(listener, SoundCategory.AMBIENT);
            server.getScheduler().performOneTick();
            assertEquals(List.of("bpvp:waves", "bpvp:wind", "bpvp:birds"), hearer.stopped);
        }
    }

    private static Core coreStub() {
        final Core core = mock(Core.class);
        when(core.isEnabled()).thenReturn(true);
        when(core.getName()).thenReturn("Core");
        return core;
    }

    /** A player who remembers which sounds they were told to stop. */
    private static final class Hearer extends PlayerMock {

        private final List<String> stopped = new ArrayList<>();

        private Hearer(ServerMock server) {
            super(server, "Hearer");
        }

        @Override
        public void stopSound(@NotNull Sound sound) {
            stopped.add(sound.name().asString());
        }
    }
}
