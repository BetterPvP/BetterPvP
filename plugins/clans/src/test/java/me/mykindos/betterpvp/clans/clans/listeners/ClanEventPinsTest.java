package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanClaimRules;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRulesConfig;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.events.ChunkClaimEvent;
import me.mykindos.betterpvp.clans.clans.events.ChunkUnclaimEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanAllianceEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanCreateEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanEnemyEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanInviteMemberEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanKickMemberEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanNeutralEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestAllianceEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestNeutralEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanRequestTrustEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanSetCoreLocationEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanTrustEvent;
import me.mykindos.betterpvp.clans.clans.events.ClanUntrustEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberDemoteEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberJoinClanEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberLeaveClanEvent;
import me.mykindos.betterpvp.clans.clans.events.MemberPromoteEvent;
import me.mykindos.betterpvp.clans.clans.repository.ClanEventEntry;
import me.mykindos.betterpvp.clans.clans.writer.ClanWriter;
import me.mykindos.betterpvp.clans.protocol.ClanEventType;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.CommandManager;
import me.mykindos.betterpvp.core.command.ICommand;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.inviting.InviteHandler;
import me.mykindos.betterpvp.core.properties.PropertyContainer;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins what happens to a clan when its events fire: territory, the core, creation, membership, ranks and relations.
 * Events go through {@link #fire}, which hands them to whichever listeners {@link #listeners} builds, in priority
 * order, the way Bukkit would.
 */
class ClanEventPinsTest {

    private static final String WOLVES = "Wolves";
    private static final String STEVE = "Steve";
    private static final String ALEX = "Alex";
    private static final String WORLD = "world";

    private final List<Event> called = new CopyOnWriteArrayList<>();
    private final Map<Long, Clan> held = new ConcurrentHashMap<>();
    private final ClanWriter writer = mock(ClanWriter.class);
    private final InviteHandler invites = mock(InviteHandler.class);
    private final CooldownManager cooldowns = mock(CooldownManager.class);
    private Field serverField;
    private Object previousServer;
    private ClanManager clanManager;
    private ClientManager clientManager;
    private Client client;
    private List<Listener> listeners;

    @BeforeEach
    void start() throws ReflectiveOperationException {
        final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
        final PluginManager plugins = mock(PluginManager.class);
        doAnswer(call -> called.add(call.getArgument(0))).when(plugins).callEvent(any());
        when(server.getPluginManager()).thenReturn(plugins);
        when(server.getPlayer(any(UUID.class))).thenReturn(null);
        when(server.getOnlinePlayers()).thenReturn(List.of());
        serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        serverField.set(null, server);

        clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getObjects()).thenReturn(held);
        doAnswer(call -> held.put(call.getArgument(0), call.getArgument(1))).when(clanManager).addObject(any(), any());
        when(clanManager.getClanByPlayer(any(Player.class))).thenReturn(Optional.empty());
        when(clanManager.getPillageHandler().isBeingPillaged(any())).thenReturn(false);

        client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.isAdministrating()).thenReturn(false);
        clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clientManager.search().online(any(Player.class))).thenReturn(client);

        when(writer.create(any())).thenReturn(CompletableFuture.completedFuture(true));
        when(cooldowns.use(any(Player.class), eq("Create Clan"), anyDouble(), anyBoolean())).thenReturn(true);

        listeners = listeners();
    }

    @AfterEach
    void stop() throws IllegalAccessException {
        serverField.set(null, previousServer);
    }

    /** The listeners that handle clan events. */
    private List<Listener> listeners() {
        final Clans clans = mock(Clans.class, RETURNS_DEEP_STUBS);
        final CommandManager commands = mock(CommandManager.class);
        final ICommand clanCommand = mock(ICommand.class);
        when(clanCommand.getSubCommands()).thenReturn(new ArrayList<>());
        when(commands.getCommand("clan")).thenReturn(Optional.of(clanCommand));
        final TypedConfig<ClanRulesConfig> rules = fixed(ClanRulesConfig.read(new ExtendedYamlConfiguration()));
        final TypedConfig<ClanEventConfig> events = fixed(ClanEventConfig.read(new ExtendedYamlConfiguration()));
        return List.of(new ClanRelationsListener(clanManager, clientManager, invites, writer),
                new ClanMembershipListener(clanManager, clientManager, clans, invites,
                        mock(OfflineMessagesHandler.class), writer, rules),
                new ClanTerritoryListener(clanManager, clientManager, mock(WorldBlockHandler.class), writer),
                new ClanCoreListener(clanManager, clientManager, writer, events),
                new ClanEventListener(clans, clanManager, clientManager, commands, cooldowns,
                        mock(OfflineMessagesHandler.class), writer, events, mock(ClanClaimRules.class)));
    }

    @Test
    @DisplayName("Claiming a chunk adds it to the clan and writes it, and a clan's first claim asks for a core")
    void aClaimIsWrittenAndTheFirstAsksForACore() {
        final Player player = player(STEVE);
        final Clan clan = clan(1, WOLVES, player);
        final Chunk chunk = chunk(world(WORLD), 2, 3);

        fire(new ChunkClaimEvent(player, clan, chunk));

        assertEquals(1, clan.getTerritory().size());
        verify(writer).claim(clan, clan.getTerritory().getFirst().getChunk(), player.getUniqueId());
        assertTrue(called.stream().anyMatch(ClanSetCoreLocationEvent.class::isInstance));

        called.clear();
        fire(new ChunkClaimEvent(player, clan, chunk(world(WORLD), 2, 4)));
        assertEquals(2, clan.getTerritory().size());
        assertTrue(called.stream().noneMatch(ClanSetCoreLocationEvent.class::isInstance));
    }

    @Test
    @DisplayName("Unclaiming a chunk removes it from the clan and writes it")
    void anUnclaimIsWritten() {
        final Player player = player(STEVE);
        final Clan clan = clan(1, WOLVES, player);
        final Chunk chunk = chunk(world(WORLD), 2, 3);
        fire(new ChunkClaimEvent(player, clan, chunk));

        fire(new ChunkUnclaimEvent(player, clan, chunk));

        assertTrue(clan.getTerritory().isEmpty());
        // Read before verifying, since a call on a mock between matchers spoils them
        final UUID unclaimer = player.getUniqueId();
        verify(writer).unclaim(eq(clan), any(), eq(unclaimer));
    }

    @Test
    @DisplayName("Pistons, explosions, breaking and clicking leave a clan core alone")
    void nothingMovesOrBreaksAClanCore() {
        final Block core = block(ClanCore.CORE_BLOCK);
        final Block dirt = block(Material.DIRT);

        final BlockPistonExtendEvent push = mock(BlockPistonExtendEvent.class);
        when(push.getBlocks()).thenReturn(List.of(dirt, core));
        fire(push);
        verify(push).setCancelled(true);

        final BlockPistonRetractEvent pull = mock(BlockPistonRetractEvent.class);
        when(pull.getBlocks()).thenReturn(List.of(dirt));
        fire(pull);
        verify(pull, never()).setCancelled(true);

        final PlayerInteractEvent click = mock(PlayerInteractEvent.class);
        when(click.getClickedBlock()).thenReturn(core);
        fire(click);
        verify(click).setCancelled(true);

        final BlockBreakEvent breakCore = new BlockBreakEvent(core, player(STEVE));
        fire(breakCore);
        assertTrue(breakCore.isCancelled());

        final BlockBreakEvent breakDirt = new BlockBreakEvent(dirt, player(STEVE));
        fire(breakDirt);
        assertFalse(breakDirt.isCancelled());

        final BlockExplodeEvent explosion = mock(BlockExplodeEvent.class);
        when(explosion.blockList()).thenReturn(new ArrayList<>(List.of(dirt, core)));
        fire(explosion);
        verify(explosion).setCancelled(true);
    }

    @Test
    @DisplayName("Creating a clan makes its creator the leader, holds it, writes it and starts it with defaults")
    void aNewClanIsLedHeldWrittenAndStartedWithDefaults() {
        final Player player = player(STEVE);
        final Clan clan = emptyClan(7, WOLVES);

        fire(new ClanCreateEvent(player, clan));

        assertEquals(ClanMember.MemberRank.LEADER, clan.getMemberByUUID(player.getUniqueId()).orElseThrow().getRank());
        assertTrue(held.containsKey(7L));
        verify(writer).create(clan);
        assertEquals(ClanEventConfig.read(new ExtendedYamlConfiguration()).getDefaultEnergy(), clan.getEnergy());
    }

    @Test
    @DisplayName("A clan isn't created while its creator is on cooldown")
    void noClanIsMadeWhileTheCreatorIsOnCooldown() {
        final Player player = player(STEVE);
        when(cooldowns.use(any(Player.class), eq("Create Clan"), anyDouble(), anyBoolean())).thenReturn(false);
        final Clan clan = emptyClan(7, WOLVES);

        fire(new ClanCreateEvent(player, clan));

        assertTrue(clan.getMembers().isEmpty());
        assertFalse(held.containsKey(7L));
        verify(writer, never()).create(any());
    }

    @Test
    @DisplayName("An invited player joins as a recruit, and one who wasn't invited is turned away")
    void onlyAnInvitedPlayerJoinsAsARecruit() {
        final Clan clan = clan(1, WOLVES, player(STEVE));
        final Player newcomer = player(ALEX);

        when(invites.isInvited(any(), eq(clan), eq("Invite"))).thenReturn(false);
        fire(new MemberJoinClanEvent(newcomer, clan));
        assertTrue(clan.getMemberByUUID(newcomer.getUniqueId()).isEmpty());
        verify(writer, never()).addMember(any(), any());

        when(invites.isInvited(any(), eq(clan), eq("Invite"))).thenReturn(true);
        fire(new MemberJoinClanEvent(newcomer, clan));
        final ClanMember member = clan.getMemberByUUID(newcomer.getUniqueId()).orElseThrow();
        assertEquals(ClanMember.MemberRank.RECRUIT, member.getRank());
        verify(writer).addMember(clan, member);
    }

    @Test
    @DisplayName("Leaving or being kicked takes the member out of the clan and writes it")
    void leavingOrBeingKickedRemovesTheMember() {
        final Player leader = player(STEVE);
        final Player leaver = player(ALEX);
        final Player kicked = player("Sam");
        final Clan clan = clan(1, WOLVES, leader);
        final ClanMember leaving = member(clan, leaver, ClanMember.MemberRank.MEMBER);
        final ClanMember kicking = member(clan, kicked, ClanMember.MemberRank.MEMBER);

        fire(new MemberLeaveClanEvent(leaver, clan));
        assertTrue(clan.getMemberByUUID(leaver.getUniqueId()).isEmpty());
        verify(writer).removeMember(clan, leaving, leaver.getUniqueId());

        final UUID kickedId = kicked.getUniqueId();
        final Client target = mock(Client.class);
        when(target.getUuid()).thenReturn(kickedId.toString());
        when(target.getUniqueId()).thenReturn(kickedId);
        when(target.getName()).thenReturn("Sam");
        fire(new ClanKickMemberEvent(leader, clan, target));
        assertTrue(clan.getMemberByUUID(kicked.getUniqueId()).isEmpty());
        verify(writer).removeMember(clan, kicking, leader.getUniqueId());
    }

    @Test
    @DisplayName("Promoting and demoting move a member one rank and write it, and stop at the top and bottom ranks")
    void promotingAndDemotingMoveOneRankWithinTheRange() {
        final Player leader = player(STEVE);
        final Clan clan = clan(1, WOLVES, leader);
        final ClanMember recruit = member(clan, player(ALEX), ClanMember.MemberRank.RECRUIT);

        fire(new MemberPromoteEvent(leader, clan, recruit));
        assertEquals(ClanMember.MemberRank.MEMBER, recruit.getRank());
        verify(writer).promote(clan, recruit, leader.getUniqueId());

        fire(new MemberDemoteEvent(leader, clan, recruit));
        assertEquals(ClanMember.MemberRank.RECRUIT, recruit.getRank());
        verify(writer).demote(clan, recruit, leader.getUniqueId());

        fire(new MemberDemoteEvent(leader, clan, recruit));
        assertEquals(ClanMember.MemberRank.RECRUIT, recruit.getRank());

        final ClanMember top = clan.getMemberByUUID(leader.getUniqueId()).orElseThrow();
        fire(new MemberPromoteEvent(leader, clan, top));
        assertEquals(ClanMember.MemberRank.LEADER, top.getRank());
    }

    @Test
    @DisplayName("Handing over leadership writes one transfer, and the old leader's step down writes nothing of its own")
    void aLeadershipHandoverIsWrittenAsOneTransfer() {
        final Player leader = player(STEVE);
        final Clan clan = clan(1, WOLVES, leader);
        final ClanMember stepping = clan.getMemberByUUID(leader.getUniqueId()).orElseThrow();
        final ClanMember heir = member(clan, player(ALEX), ClanMember.MemberRank.ADMIN);

        fire(new MemberDemoteEvent(leader, clan, stepping, true));
        fire(new MemberPromoteEvent(leader, clan, heir, true));

        assertEquals(ClanMember.MemberRank.LEADER, heir.getRank());
        verify(writer).transferLeadership(clan, stepping, heir);
        verify(writer, never()).demote(any(), any(), any());
        verify(writer, never()).promote(any(), any(), any());
    }

    @Test
    @DisplayName("Allying, trusting and untrusting change both clans and write each change")
    void allianceAndTrustChangeBothClans() {
        final Player player = player(STEVE);
        final Clan wolves = clan(1, WOLVES, player);
        final Clan bears = clan(2, "Bears", player(ALEX));

        fire(new ClanAllianceEvent(player, wolves, bears));
        assertTrue(wolves.isAllied(bears));
        assertTrue(bears.isAllied(wolves));
        verify(writer).ally(wolves, bears, player.getUniqueId());

        fire(new ClanTrustEvent(player, wolves, bears));
        assertTrue(wolves.getAlliance(bears).orElseThrow().isTrusted());
        assertTrue(bears.getAlliance(wolves).orElseThrow().isTrusted());
        verify(writer).setTrust(wolves, bears, true, player.getUniqueId());

        fire(new ClanUntrustEvent(player, wolves, bears));
        assertFalse(wolves.getAlliance(bears).orElseThrow().isTrusted());
        verify(writer).setTrust(wolves, bears, false, player.getUniqueId());
    }

    @Test
    @DisplayName("Enemying ends an alliance first, and going neutral ends the enemy, on both sides")
    void enemyEndsAnAllianceFirstAndNeutralEndsTheEnemy() {
        final Player player = player(STEVE);
        final Clan wolves = clan(1, WOLVES, player);
        final Clan bears = clan(2, "Bears", player(ALEX));
        fire(new ClanAllianceEvent(player, wolves, bears));

        fire(new ClanEnemyEvent(player, wolves, bears));
        assertFalse(wolves.isAllied(bears));
        assertTrue(wolves.isEnemy(bears));
        assertTrue(bears.isEnemy(wolves));
        final InOrder order = inOrder(writer);
        order.verify(writer).removeAlliance(wolves, bears, player.getUniqueId());
        order.verify(writer).enemy(wolves, bears, player.getUniqueId());

        fire(new ClanNeutralEvent(player, wolves, bears));
        assertFalse(wolves.isEnemy(bears));
        assertFalse(bears.isEnemy(wolves));
        verify(writer).removeEnemy(wolves, bears, player.getUniqueId());
    }

    @Test
    @DisplayName("An invite and each relation request record one event naming who sent it and to whom")
    void invitesAndRequestsAreRecorded() {
        final Player player = player(STEVE);
        final Player invited = player("Sam");
        final Clan wolves = clan(1, WOLVES, player);
        final Clan bears = clan(2, "Bears", player(ALEX));

        fire(new ClanInviteMemberEvent(player, wolves, invited));
        fire(new ClanRequestAllianceEvent(player, wolves, bears));
        fire(new ClanRequestTrustEvent(player, wolves, bears));
        fire(new ClanEnemyEvent(player, wolves, bears));
        fire(new ClanRequestNeutralEvent(player, wolves, bears));

        final ArgumentCaptor<ClanEventEntry> recorded = ArgumentCaptor.forClass(ClanEventEntry.class);
        verify(writer, times(4)).record(recorded.capture());
        final List<ClanEventEntry> events = recorded.getAllValues();
        assertEquals(List.of(ClanEventType.INVITE, ClanEventType.ALLIANCE_REQUEST, ClanEventType.TRUST_REQUEST,
                ClanEventType.NEUTRAL_REQUEST), events.stream().map(ClanEventEntry::getType).toList());
        for (ClanEventEntry event : events) {
            assertEquals(1L, event.getClan());
            assertEquals(WOLVES, event.getClanName());
            assertEquals(player.getUniqueId(), event.getActor());
        }
        assertEquals(invited.getUniqueId(), events.getFirst().getTargetMember());
        for (ClanEventEntry request : events.subList(1, 4)) {
            assertEquals(2L, request.getTargetClan());
            assertEquals("Bears", request.getTargetClanName());
        }
    }

    /** Hands the event to every matching handler of the listeners under test, in Bukkit's priority order. */
    private void fire(Event event) {
        final List<Map.Entry<Listener, Method>> handlers = new ArrayList<>();
        for (Listener listener : listeners) {
            for (Method method : listener.getClass().getMethods()) {
                final EventHandler handler = method.getAnnotation(EventHandler.class);
                if (handler != null && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isAssignableFrom(event.getClass())) {
                    handlers.add(Map.entry(listener, method));
                }
            }
        }
        handlers.sort(Comparator.comparingInt(entry -> entry.getValue().getAnnotation(EventHandler.class).priority().getSlot()));
        for (Map.Entry<Listener, Method> entry : handlers) {
            final EventHandler handler = entry.getValue().getAnnotation(EventHandler.class);
            if (handler.ignoreCancelled() && event instanceof Cancellable cancellable && cancellable.isCancelled()) {
                continue;
            }
            try {
                entry.getValue().invoke(entry.getKey(), event);
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(entry.getValue().getName() + " failed", exception.getCause());
            }
        }
    }

    private Clan clan(long id, String name, Player leader) {
        final Clan clan = emptyClan(id, name);
        member(clan, leader, ClanMember.MemberRank.LEADER);
        held.put(id, clan);
        return clan;
    }

    /**
     * A clan whose own methods run for real. Its constructor can't: the default banner and the core's vault reach
     * the server's item internals and the plugin's class loader, neither of which a plugin test has.
     */
    private static Clan emptyClan(long id, String name) {
        final Clan clan = mock(Clan.class, CALLS_REAL_METHODS);
        try {
            set(clan, Clan.class, "id", id);
            set(clan, Clan.class, "core", mock(ClanCore.class));
            final Field properties = PropertyContainer.class.getDeclaredField("properties");
            set(clan, PropertyContainer.class, "properties", properties.getType().getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
        clan.setName(name);
        clan.setMembers(new ArrayList<>());
        clan.setAlliances(new ArrayList<>());
        clan.setEnemies(new ArrayList<>());
        clan.setTerritory(new ArrayList<>());
        return clan;
    }

    private static void set(Object target, Class<?> owner, String name, Object value) throws ReflectiveOperationException {
        final Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static ClanMember member(Clan clan, Player player, ClanMember.MemberRank rank) {
        final ClanMember member = new ClanMember(player.getUniqueId(), rank, player.getName());
        clan.getMembers().add(member);
        return member;
    }

    private static Player player(String name) {
        final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn(name);
        return player;
    }

    private static World world(String name) {
        final World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        return world;
    }

    private static Chunk chunk(World world, int x, int z) {
        final Chunk chunk = mock(Chunk.class);
        when(chunk.getWorld()).thenReturn(world);
        when(chunk.getX()).thenReturn(x);
        when(chunk.getZ()).thenReturn(z);
        return chunk;
    }

    private static Block block(Material type) {
        final Block block = mock(Block.class);
        when(block.getType()).thenReturn(type);
        return block;
    }

    @SuppressWarnings("unchecked")
    private static <T> TypedConfig<T> fixed(T value) {
        final TypedConfig<T> config = mock(TypedConfig.class);
        when(config.get()).thenReturn(value);
        return config;
    }
}
