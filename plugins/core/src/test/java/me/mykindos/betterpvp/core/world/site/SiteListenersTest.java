package me.mykindos.betterpvp.core.world.site;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.effects.EffectTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("The site listeners")
class SiteListenersTest {

    private ServerMock server;
    private WorldMock spawn;
    private WorldMock camp;
    private PlayerMock player;
    private MockedStatic<JavaPlugin> plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        // The vanish effect type looks Core up when it is first loaded
        plugin = Mockito.mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class, Answers.RETURNS_DEEP_STUBS));
        spawn = server.addSimpleWorld("spawn");
        camp = server.addSimpleWorld(SiteWorlds.WORLD_ROOT + "camp_1");
        player = new Lister(server, "Player");
        server.addPlayer(player);
        player.teleport(new Location(spawn, 0, 64, 0));
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    private PlayerJoinEvent join() {
        return new PlayerJoinEvent(player, (Component) null);
    }

    @Nested
    @DisplayName("counting who is in each site instance")
    class Occupancy {

        private final SiteInstances instances = mock(SiteInstances.class);
        private final SiteOccupancyListener listener = new SiteOccupancyListener(instances);
        private SiteInstance campInstance;
        private SiteInstance spawnInstance;

        @BeforeEach
        void sites() {
            campInstance = instance(SiteInstance.State.READY);
            spawnInstance = instance(SiteInstance.State.READY);
            when(instances.byWorld(any())).thenReturn(Optional.empty());
            when(instances.byWorld(camp.getName())).thenReturn(Optional.of(campInstance));
            when(instances.byWorld(spawn.getName())).thenReturn(Optional.of(spawnInstance));
        }

        @Test
        @DisplayName("changing world leaves the old world's instance and enters the new one's")
        void changingWorld() {
            player.teleport(new Location(camp, 0, 64, 0));

            listener.onChangedWorld(new PlayerChangedWorldEvent(player, spawn));

            verify(instances).exit(spawnInstance, player.getUniqueId());
            verify(instances).enter(campInstance, player.getUniqueId());
        }

        @Test
        @DisplayName("quitting or dying leaves the instance the player is in")
        void leaving() {
            player.teleport(new Location(camp, 0, 64, 0));

            final PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
            when(quit.getPlayer()).thenReturn(player);
            listener.onQuit(quit);
            final PlayerDeathEvent death = mock(PlayerDeathEvent.class);
            when(death.getEntity()).thenReturn(player);
            listener.onDeath(death);

            verify(instances, times(2)).exit(campInstance, player.getUniqueId());
        }

        @Test
        @DisplayName("logging in inside a ready instance counts the player in")
        void joinInsideAReadyInstance() {
            player.teleport(new Location(camp, 0, 64, 0));

            listener.onJoin(join());

            verify(instances).enter(campInstance, player.getUniqueId());
        }

        @Test
        @DisplayName("logging in outside the site worlds, or inside an instance that isn't ready, counts nobody")
        void joinElsewhere() {
            listener.onJoin(join());

            final SiteInstance loading = instance(SiteInstance.State.DORMANT);
            when(instances.byWorld(camp.getName())).thenReturn(Optional.of(loading));
            player.teleport(new Location(camp, 0, 64, 0));
            listener.onJoin(join());

            verify(instances, never()).enter(any(), any());
        }

        private SiteInstance instance(SiteInstance.State state) {
            return new SiteInstance(UUID.randomUUID(), SiteKey.of("camp", 1L), camp.getName(), state);
        }
    }

    @Nested
    @DisplayName("listing players by presence")
    class Listing {

        private final Presence presence = mock(Presence.class);
        private final EffectManager effects = mock(EffectManager.class);
        private final PresenceListener listener = new PresenceListener(presence, effects);
        private PlayerMock other;

        @BeforeEach
        void other() {
            other = new Lister(server, "Other");
            server.addPlayer(other);
        }

        @Test
        @DisplayName("players who see each other are listed both ways, and those who don't are unlisted")
        void listsBothWays() {
            when(presence.sees(player, other)).thenReturn(true);
            when(presence.sees(other, player)).thenReturn(false);

            listener.onJoin(join());

            assertTrue(player.isListed(other));
            assertFalse(other.isListed(player));
        }

        @Test
        @DisplayName("changing world rebuilds the listing")
        void changingWorld() {
            when(presence.sees(any(Player.class), any(Player.class))).thenReturn(false);
            listener.onJoin(join());
            assertFalse(player.isListed(other));

            when(presence.sees(any(Player.class), any(Player.class))).thenReturn(true);
            listener.onChangedWorld(new PlayerChangedWorldEvent(player, spawn));

            assertTrue(player.isListed(other));
            assertTrue(other.isListed(player));
        }

        @Test
        @DisplayName("a vanished player stays unlisted whatever presence says")
        void vanished() {
            when(presence.sees(any(Player.class), any(Player.class))).thenReturn(true);
            when(effects.hasEffect(other, EffectTypes.VANISH)).thenReturn(true);

            listener.onJoin(join());

            assertFalse(player.isListed(other));
            assertTrue(other.isListed(player));
        }
    }

    /** A player who keeps their own tab list, as MockBukkit doesn't. */
    private static final class Lister extends PlayerMock {

        private final Set<UUID> unlisted = new HashSet<>();

        private Lister(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public boolean listPlayer(@NotNull Player other) {
            return unlisted.remove(other.getUniqueId());
        }

        @Override
        public boolean unlistPlayer(@NotNull Player other) {
            return unlisted.add(other.getUniqueId());
        }

        @Override
        public boolean isListed(@NotNull Player other) {
            return !unlisted.contains(other.getUniqueId());
        }
    }
}
