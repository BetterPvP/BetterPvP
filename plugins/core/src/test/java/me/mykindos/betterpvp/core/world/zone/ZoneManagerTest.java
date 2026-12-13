package me.mykindos.betterpvp.core.world.zone;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import net.kyori.adventure.key.Key;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Zones resolve by priority and decide access, game mode and enter/exit")
class ZoneManagerTest {

    private ServerMock server;
    private World world;
    private World other;
    private PlayerMock player;
    private ZoneManager zones;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("zones");
        other = server.addSimpleWorld("elsewhere");
        player = server.addPlayer();
        zones = new ZoneManager();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a location resolves to the zone covering its chunk, else the world's default, else nothing")
    void resolutionFallsBackToTheDefault() {
        assertFalse(zones.isActive());
        final Zone harbour = zones.register(chunkZone("harbour", 0, 0, 0));
        final Zone common = zone("common", GlobalBounds.world(world), 0);

        assertSame(harbour, zones.getZoneAt(at(world, 5, 5)));
        assertNull(zones.getZoneAt(at(world, 40, 40)));

        zones.setDefaultZone(world, common);
        assertSame(common, zones.getZoneAt(at(world, 40, 40)));
        assertNull(zones.getZoneAt(at(other, 40, 40)));
        assertTrue(zones.isActive());
        assertEquals(Optional.of(common), zones.getZone(Key.key("test", "common")));
    }

    @Test
    @DisplayName("on overlap the highest priority wins, and the first registered wins a tie")
    void theHighestPriorityWins() {
        final Zone low = zones.register(chunkZone("low", 0, 0, 0));
        final Zone high = zones.register(chunkZone("high", 5, 0, 0));
        final Zone tie = zones.register(chunkZone("tie", 5, 0, 0));
        final Zone ambient = zones.register(zone("ambient",
                new GlobalBounds(world, location -> location.getBlockX() < 2), 3));

        assertSame(high, zones.getZoneAt(at(world, 1, 1)));
        assertEquals(Set.of(low, high, tie, ambient), Set.copyOf(zones.getZonesAt(at(world, 1, 1))));

        zones.unregister(high);
        zones.unregister(tie);
        assertSame(ambient, zones.getZoneAt(at(world, 1, 1)));
        assertSame(low, zones.getZoneAt(at(world, 8, 1)));
        assertEquals(List.of(low), zones.getZonesAt(at(world, 8, 1)));
    }

    @Test
    @DisplayName("an external provider's zones compete too, and listing dedupes by key with registered zones first")
    void providersCompeteAndListingDedupes() {
        final Zone registered = zones.register(chunkZone("claim", 0, 0, 0));
        final Zone territory = zone("territory", GlobalBounds.world(world), 10);
        final Zone shadow = zone("claim", GlobalBounds.world(world), 99);
        zones.addProvider(new ZoneProvider() {
            @Override
            public Stream<Zone> zonesAt(Location location) {
                return Stream.of(territory).filter(zone -> zone.contains(location));
            }

            @Override
            public Collection<Zone> zones() {
                return List.of(territory, shadow);
            }
        });

        assertSame(territory, zones.getZoneAt(at(world, 1, 1)));
        final List<Zone> all = new ArrayList<>(zones.getAllZones());
        assertEquals(2, all.size());
        assertTrue(all.contains(registered) && all.contains(territory));
        assertTrue(all.stream().noneMatch(zone -> zone == shadow));
    }

    @Test
    @DisplayName("a tag counts if any covering zone carries it, not just the winner")
    void anyCoveringZoneCountsForATag() {
        zones.register(Zone.builder().key(Key.key("test", "safe")).bounds(chunks(world, 0, 0)).priority(0)
                .tag(Zones.SAFE).build());
        zones.register(chunkZone("arena", 9, 0, 0));
        zones.register(Zone.builder().key(Key.key("test", "pvp")).bounds(new GlobalBounds(world, l -> l.getBlockZ() > 100))
                .tag(Zones.PVP).build());

        assertTrue(zones.hasTagAt(at(world, 1, 1), Zones.SAFE));
        assertFalse(zones.hasTagAt(at(world, 1, 1), Zones.PVP));
        assertTrue(zones.hasTagAt(at(world, 1, 200), Zones.PVP));
    }

    @Test
    @DisplayName("the game mode comes from the highest zone that answers, then the world default")
    void theGameModeComesFromTheHighestAnsweringZone() {
        player.teleport(at(world, 1, 1));
        assertNull(zones.getGameModeAt(player));

        zones.register(gameModeZone("town", 0, player -> GameMode.ADVENTURE));
        zones.register(gameModeZone("plaza", 5, player -> GameMode.CREATIVE));
        zones.register(gameModeZone("decor", 9, player -> null));
        assertEquals(GameMode.CREATIVE, zones.getGameModeAt(player));

        player.teleport(at(world, 40, 40));
        zones.setDefaultZone(world, Zone.builder().key(Key.key("test", "default")).bounds(GlobalBounds.world(world))
                .gameMode(ZoneGameMode.of(GameMode.SURVIVAL)).build());
        assertEquals(GameMode.SURVIVAL, zones.getGameModeAt(player));
    }

    @Test
    @DisplayName("a denying rule beats an allowing one, and a listener can overrule both")
    void rulesThenListenersDecideAccess() {
        final ZoneRuleContainer rules = new ZoneRuleContainer()
                .add(context -> Event.Result.ALLOW)
                .add(context -> context.getInteraction() == ZoneInteraction.BREAK ? Event.Result.DENY : Event.Result.DEFAULT);
        final Zone keep = zones.register(Zone.builder().key(Key.key("test", "keep")).bounds(chunks(world, 0, 0))
                .rules(rules).build());
        final Location inside = at(world, 1, 1);

        assertEquals(Event.Result.DEFAULT, zones.queryAccess(player, at(world, 40, 40), ZoneInteraction.BREAK, null));
        assertEquals(Event.Result.DENY, zones.queryAccess(player, inside, ZoneInteraction.BREAK, null));
        assertEquals(Event.Result.ALLOW, zones.queryAccess(player, inside, ZoneInteraction.PLACE, null));
        assertFalse(rules.isEmpty());

        final List<Boolean> informed = new ArrayList<>();
        final Plugin plugin = MockBukkit.createMockPlugin();
        server.getPluginManager().registerEvent(ZoneInteractEvent.class, mock(Listener.class), EventPriority.NORMAL,
                (listener, event) -> {
                    final ZoneInteractEvent interact = (ZoneInteractEvent) event;
                    informed.add(interact.isInform());
                    interact.setResult(Event.Result.ALLOW);
                }, plugin);

        assertEquals(Event.Result.ALLOW, zones.queryAccess(player, inside, ZoneInteraction.BREAK, null, false));
        assertEquals(Event.Result.ALLOW, zones.queryAccess(player, keep, inside, ZoneInteraction.BREAK, null));
        assertEquals(List.of(false, true), informed);
    }

    @Test
    @DisplayName("moving between zones fires exit before enter and tracks the player's zone")
    void movingFiresExitThenEnter() {
        final Zone a = zones.register(chunkZone("a", 0, 0, 0));
        final Zone b = zones.register(chunkZone("b", 0, 1, 0));
        zones.updateZone(player, at(world, 1, 1));
        zones.updateZone(player, at(world, 2, 2));
        zones.updateZone(player, at(world, 20, 1));
        assertTrue(zones.isInZone(player, Key.key("test", "b")));
        assertFalse(zones.isInZone(player, Key.key("test", "a")));
        zones.updateZone(player, at(world, 100, 100));

        final List<String> fired = server.getPluginManager().getFiredEvents()
                .filter(event -> event instanceof PlayerEnterZoneEvent || event instanceof PlayerExitZoneEvent)
                .map(event -> event instanceof PlayerEnterZoneEvent enter
                        ? "enter " + enter.getZone().getKey().value()
                        : "exit " + ((PlayerExitZoneEvent) event).getZone().getKey().value())
                .toList();
        assertEquals(List.of("enter a", "exit a", "enter b", "exit b"), fired);
        assertNull(zones.getZone(player));
        zones.updateZone(player, at(world, 1, 1));
        zones.clear(player);
        assertNull(zones.getZone(player));
        assertSame(a, zones.getZoneAt(at(world, 1, 1)));
        assertSame(b, zones.getZoneAt(at(world, 17, 1)));
    }

    @Test
    @DisplayName("a no-build zone stops breaking, placing and opening containers, unless the player administrates")
    void noBuildStopsBuildingButNotAdmins() {
        final ClientManager clients = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        final NoBuildRule rule = new NoBuildRule(clients);
        final Zone zone = chunkZone("spawn", 0, 0, 0);
        final Block chest = mock(Block.class);
        when(chest.getState()).thenReturn(mock(Chest.class));

        assertEquals(Event.Result.DENY, rule.evaluate(context(zone, ZoneInteraction.BREAK, null)));
        assertEquals(Event.Result.DENY, rule.evaluate(context(zone, ZoneInteraction.PLACE, null)));
        assertEquals(Event.Result.DENY, rule.evaluate(context(zone, ZoneInteraction.INTERACT, chest)));
        assertEquals(Event.Result.DEFAULT, rule.evaluate(context(zone, ZoneInteraction.INTERACT, null)));
        assertEquals(Event.Result.DEFAULT, rule.evaluate(context(zone, ZoneInteraction.DAMAGE, null)));

        when(clients.search().online(player).isAdministrating()).thenReturn(true);
        assertEquals(Event.Result.DEFAULT, rule.evaluate(context(zone, ZoneInteraction.BREAK, null)));
    }

    private ZoneActionContext context(Zone zone, ZoneInteraction interaction, Block block) {
        return ZoneActionContext.builder().player(player).zone(zone).interaction(interaction)
                .location(at(world, 1, 1)).block(block).build();
    }

    private Zone gameModeZone(String name, int priority, ZoneGameMode gameMode) {
        return Zone.builder().key(Key.key("test", name)).bounds(chunks(world, 0, 0)).priority(priority)
                .gameMode(gameMode).build();
    }

    private Zone chunkZone(String name, int priority, int chunkX, int chunkZ) {
        return zone(name, chunks(world, chunkX, chunkZ), priority);
    }

    private static Zone zone(String name, ZoneBounds bounds, int priority) {
        return Zone.builder().key(Key.key("test", name)).bounds(bounds).priority(priority).build();
    }

    private static ChunkBounds chunks(World world, int chunkX, int chunkZ) {
        final LongOpenHashSet keys = new LongOpenHashSet();
        keys.add(Chunk.getChunkKey(chunkX, chunkZ));
        return new ChunkBounds(world, keys);
    }

    private static Location at(World world, int x, int z) {
        return new Location(world, x, 64, z);
    }
}
