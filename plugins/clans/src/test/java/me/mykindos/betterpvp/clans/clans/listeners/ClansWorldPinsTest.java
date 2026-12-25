package me.mykindos.betterpvp.clans.clans.listeners;

import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.clans.core.ClanCore;
import me.mykindos.betterpvp.clans.clans.core.storage.ClanInventories;
import me.mykindos.betterpvp.clans.clans.core.vault.restriction.ClanVaultRestrictions;
import me.mykindos.betterpvp.clans.clans.zone.ClanZones;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.effects.EffectManager;
import me.mykindos.betterpvp.core.energy.EnergyService;
import me.mykindos.betterpvp.core.framework.blocktag.BlockTagManager;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.properties.PropertyContainer;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneInteractEvent;
import me.mykindos.betterpvp.core.world.zone.ZoneInteraction;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pins what ClansWorldListener allows in the world: building and opening things in clan territory, pistons, mob
 * spawns, buckets and the core. Events go through {@link #fire}, which hands them to whichever listeners
 * {@link #listeners} builds, in priority order, the way Bukkit would.
 */
class ClansWorldPinsTest {

    private static final String STEVE = "Steve";
    private static final String WOLVES = "Wolves";

    private final World world = mock(World.class);
    private int nextBlock;
    private Field serverField;
    private Object previousServer;
    private ClanManager clanManager;
    private Client client;
    private List<Listener> listeners;

    @BeforeEach
    void start() throws ReflectiveOperationException {
        final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
        when(server.getOnlinePlayers()).thenReturn(List.of());
        serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        serverField.set(null, server);
        when(world.getName()).thenReturn("world");

        clanManager = mock(ClanManager.class, RETURNS_DEEP_STUBS);
        when(clanManager.getClanByPlayer(any(Player.class))).thenReturn(Optional.empty());
        when(clanManager.getClanByLocation(any(Location.class))).thenReturn(Optional.empty());
        when(clanManager.getPillageHandler().isPillaging(any(), any())).thenReturn(false);
        client = mock(Client.class, RETURNS_DEEP_STUBS);
        when(client.isAdministrating()).thenReturn(false);
        final ClientManager clientManager = mock(ClientManager.class, RETURNS_DEEP_STUBS);
        when(clientManager.search().online(any(Player.class))).thenReturn(client);

        listeners = listeners(clientManager);
    }

    @AfterEach
    void stop() throws IllegalAccessException {
        serverField.set(null, previousServer);
    }

    /** The listeners that rule the clan world. */
    @SuppressWarnings("unchecked")
    private List<Listener> listeners(ClientManager clientManager) {
        final TypedConfig<ClaimRulesConfig> rules = mock(TypedConfig.class);
        when(rules.get()).thenReturn(ClaimRulesConfig.read(new ExtendedYamlConfiguration()));
        final Clans clans = mock(Clans.class, RETURNS_DEEP_STUBS);
        when(clans.getName()).thenReturn("Clans");
        when(clans.namespace()).thenReturn("clans");
        final CooldownManager cooldowns = mock(CooldownManager.class);
        final ItemRegistry items = mock(ItemRegistry.class);
        final ItemFactory itemFactory = mock(ItemFactory.class);
        final ZoneManager zones = mock(ZoneManager.class);
        final WorldBlockHandler blocks = mock(WorldBlockHandler.class);
        final BlockTagManager tags = mock(BlockTagManager.class);
        return List.of(new TerritoryProtectionListener(clanManager, clientManager, rules, cooldowns, zones, clans,
                        items, itemFactory),
                new ClanWorldEnvironmentListener(clanManager, clientManager, tags, zones, rules, blocks),
                new ClansWorldListener(clanManager, clientManager, clans,
                        mock(EffectManager.class), mock(EnergyService.class), itemFactory, mock(ItemTrail.class), zones,
                        mock(ClanInventories.class), mock(ClanVaultRestrictions.class)));
    }

    @Test
    @DisplayName("Only members and up break blocks in their own clan's land, strangers never do, and administrators always may")
    void breakingInTerritoryNeedsAMemberOfThatClan() {
        final Player owner = player(STEVE);
        final Clan wolves = clan(1, WOLVES, owner, ClanMember.MemberRank.MEMBER);
        final Player recruit = player("Alex");
        final Clan recruits = clan(1, WOLVES, recruit, ClanMember.MemberRank.RECRUIT);
        final Player stranger = player("Sam");
        final Clan bears = clan(2, "Bears", stranger, ClanMember.MemberRank.LEADER);
        final Block stone = block(Material.STONE);
        when(clanManager.getClanByLocation(any(Location.class))).thenReturn(Optional.of(wolves));

        assertEquals(Event.Result.DEFAULT, interact(owner, wolves, stone, ZoneInteraction.BREAK));
        assertEquals(Event.Result.DENY, interact(recruit, recruits, stone, ZoneInteraction.BREAK));
        assertEquals(Event.Result.DENY, interact(stranger, bears, stone, ZoneInteraction.BREAK));

        when(client.isAdministrating()).thenReturn(true);
        assertEquals(Event.Result.DEFAULT, interact(stranger, bears, stone, ZoneInteraction.BREAK));
    }

    @Test
    @DisplayName("In another clan's land, redstone ore and a trusted ally's door are let through before the usable-block check")
    void redstoneOreAndATrustedAllysDoorAreLetThrough() {
        final Clan wolves = clan(1, WOLVES, player(STEVE), ClanMember.MemberRank.LEADER);
        wolves.setOnline(true);
        final Player ally = player("Alex");
        final Clan bears = clan(2, "Bears", ally, ClanMember.MemberRank.LEADER);
        when(clanManager.getClanByLocation(any(Location.class))).thenReturn(Optional.of(wolves));

        // The refusal itself rests on BlockKinds.usable, which reads Paper's block registry, and a plugin's test
        // classpath can't load that. Reaching it throws here, so a DEFAULT verdict proves the early return was taken.
        final Block ore = block(Material.REDSTONE_ORE);
        assertEquals(Event.Result.DEFAULT, interact(ally, bears, ore, ZoneInteraction.INTERACT));

        final Block door = block(Material.OAK_DOOR);
        when(door.getBlockData()).thenReturn(mock(Door.class));
        when(clanManager.getRelation(bears, wolves)).thenReturn(ClanRelation.ALLY_TRUST);
        assertEquals(Event.Result.DEFAULT, interact(ally, bears, door, ZoneInteraction.INTERACT));
    }

    @Test
    @DisplayName("A piston placed outside any clan's land is refused, unless an administrator places it")
    void pistonsStayInsideClaims() {
        final BlockPlaceEvent wild = placed(player(STEVE), block(Material.PISTON));
        fire(wild);
        verify(wild).setCancelled(true);

        final BlockPlaceEvent dirt = placed(player(STEVE), block(Material.DIRT));
        fire(dirt);
        verify(dirt, never()).setCancelled(true);

        when(client.isAdministrating()).thenReturn(true);
        final BlockPlaceEvent admin = placed(player(STEVE), block(Material.PISTON));
        fire(admin);
        verify(admin, never()).setCancelled(true);
    }

    @Test
    @DisplayName("A piston can't pull a block out of another clan's land")
    void pistonsDontPullFromAnotherClan() {
        final Clan wolves = clan(1, WOLVES, player(STEVE), ClanMember.MemberRank.LEADER);
        final Block piston = block(Material.STICKY_PISTON);
        final Block pulled = block(Material.STONE);
        when(clanManager.getClanByLocation(piston.getLocation())).thenReturn(Optional.empty());
        when(clanManager.getClanByLocation(pulled.getLocation())).thenReturn(Optional.of(wolves));

        final BlockPistonRetractEvent retract = mock(BlockPistonRetractEvent.class);
        when(retract.getBlock()).thenReturn(piston);
        when(retract.getBlocks()).thenReturn(List.of(pulled));
        fire(retract);
        verify(retract, atLeastOnce()).setCancelled(true);
    }

    @Test
    @DisplayName("Mobs don't spawn naturally in clan land, and spawn eggs never work")
    void mobSpawns() {
        final Clan wolves = clan(1, WOLVES, player(STEVE), ClanMember.MemberRank.LEADER);
        final Location claimed = new Location(world, 1, 64, 1);
        final Location wild = new Location(world, 500, 64, 500);
        when(clanManager.getClanByLocation(claimed)).thenReturn(Optional.of(wolves));

        assertCancelled(true, spawn(claimed, CreatureSpawnEvent.SpawnReason.NATURAL));
        assertCancelled(false, spawn(wild, CreatureSpawnEvent.SpawnReason.NATURAL));
        assertCancelled(true, spawn(wild, CreatureSpawnEvent.SpawnReason.EGG));
    }

    @Test
    @DisplayName("Water and lava buckets break when used, unless an administrator uses them")
    void bucketsBreak() {
        final Player player = player(STEVE);
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);

        final PlayerInteractEvent water = bucket(player, Material.WATER_BUCKET);
        fire(water);
        verify(water).setUseItemInHand(Event.Result.DENY);
        verify(inventory).remove(Material.WATER_BUCKET);

        final PlayerInteractEvent lava = bucket(player, Material.LAVA_BUCKET);
        fire(lava);
        verify(lava).setUseItemInHand(Event.Result.DENY);
        verify(inventory).remove(Material.LAVA_BUCKET);

        when(client.isAdministrating()).thenReturn(true);
        final PlayerInteractEvent adminWater = bucket(player, Material.WATER_BUCKET);
        fire(adminWater);
        verify(adminWater, never()).setUseItemInHand(Event.Result.DENY);
        final PlayerInteractEvent adminLava = bucket(player, Material.LAVA_BUCKET);
        fire(adminLava);
        verify(adminLava, never()).setUseItemInHand(Event.Result.DENY);
    }

    @Test
    @DisplayName("An exploding respawn anchor is cancelled, as the clan core is one")
    void theCoreDoesNotExplode() {
        final BlockExplodeEvent core = mock(BlockExplodeEvent.class);
        final Block anchor = block(ClanCore.CORE_BLOCK);
        when(core.getBlock()).thenReturn(anchor);
        when(core.blockList()).thenReturn(new ArrayList<>());
        fire(core);
        verify(core).setCancelled(true);
    }

    private Event.Result interact(Player player, Clan playerClan, Block block, ZoneInteraction interaction) {
        when(clanManager.getClanByPlayer(player)).thenReturn(Optional.of(playerClan));
        final Zone territory = mock(Zone.class);
        when(territory.hasTag(ClanZones.TERRITORY)).thenReturn(true);
        final ZoneInteractEvent event = new ZoneInteractEvent(player, territory, block, block.getLocation(),
                interaction, Event.Result.DEFAULT);
        fire(event);
        return event.getResult();
    }

    private static void assertCancelled(boolean expected, Cancellable event) {
        assertEquals(expected, event.isCancelled());
    }

    private CreatureSpawnEvent spawn(Location at, CreatureSpawnEvent.SpawnReason reason) {
        // Real methods, so the cancelled flag the listener sets is the one the test reads
        final CreatureSpawnEvent event = mock(CreatureSpawnEvent.class, CALLS_REAL_METHODS);
        doReturn(at).when(event).getLocation();
        doReturn(reason).when(event).getSpawnReason();
        final LivingEntity zombie = mock(LivingEntity.class);
        when(zombie.getType()).thenReturn(EntityType.ZOMBIE);
        doReturn(zombie).when(event).getEntity();
        doReturn(EntityType.ZOMBIE).when(event).getEntityType();
        fire(event);
        return event;
    }

    private static BlockPlaceEvent placed(Player player, Block block) {
        final BlockPlaceEvent event = mock(BlockPlaceEvent.class);
        when(event.getBlock()).thenReturn(block);
        when(event.getBlockPlaced()).thenReturn(block);
        when(event.getPlayer()).thenReturn(player);
        when(event.getItemInHand()).thenReturn(mock(ItemStack.class));
        return event;
    }

    private static PlayerInteractEvent bucket(Player player, Material type) {
        final ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(type);
        final PlayerInteractEvent event = mock(PlayerInteractEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getItem()).thenReturn(item);
        when(event.getAction()).thenReturn(Action.LEFT_CLICK_AIR);
        return event;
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
        handlers.sort(Comparator.comparingInt(
                entry -> entry.getValue().getAnnotation(EventHandler.class).priority().getSlot()));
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

    private Clan clan(long id, String name, Player member, ClanMember.MemberRank rank) {
        final Clan clan = mock(Clan.class, CALLS_REAL_METHODS);
        try {
            set(clan, Clan.class, "id", id);
            set(clan, Clan.class, "core", mock(ClanCore.class));
            final Field properties = PropertyContainer.class.getDeclaredField("properties");
            set(clan, PropertyContainer.class, "properties",
                    properties.getType().getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
        clan.setName(name);
        clan.setMembers(new ArrayList<>(List.of(new ClanMember(member.getUniqueId(), rank, member.getName()))));
        clan.setAlliances(new ArrayList<>());
        clan.setEnemies(new ArrayList<>());
        clan.setTerritory(new ArrayList<>());
        return clan;
    }

    private static void set(Object target, Class<?> owner, String name, Object value)
            throws ReflectiveOperationException {
        final Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Player player(String name) {
        final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn(name);
        return player;
    }

    private Block block(Material type) {
        final Block block = mock(Block.class);
        when(block.getType()).thenReturn(type);
        when(block.getWorld()).thenReturn(world);
        final Location location = new Location(world, nextBlock++, 64, 0);
        when(block.getLocation()).thenReturn(location);
        return block;
    }
}
