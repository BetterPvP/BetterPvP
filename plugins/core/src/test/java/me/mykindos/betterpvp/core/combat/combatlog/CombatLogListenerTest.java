package me.mykindos.betterpvp.core.combat.combatlog;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.events.ClientQuitEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.world.WorldHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Sheep;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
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
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Quitting in a fight leaves a combat log sheep behind: a player in combat, or carrying a valuable item, quits unsafely
 * and gets a sheep, while staff and players in creative or spectator always quit safely. The sheep can't be hurt,
 * clicking it hands it over, and it goes when it expires or its owner returns.
 */
class CombatLogListenerTest {

    private ServerMock server;
    private CombatLogManager logs;
    private TypedConfig<CombatConfig> config;
    private CombatLogListener listener;
    private PlayerMock player;
    private Client client;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        logs = spy(new ConstructorGraph(Map.of()).get(CombatLogManager.class));
        config = mock(TypedConfig.class);
        when(config.get()).thenReturn(config(true, List.of("TNT")));
        listener = new ConstructorGraph(Map.of(CombatLogManager.class, logs, WorldHandler.class, mock(WorldHandler.class),
                OfflineMessagesHandler.class, mock(OfflineMessagesHandler.class), ClientManager.class, mock(ClientManager.class),
                TypedConfig.class, config)).get(CombatLogListener.class);
        server.getPluginManager().registerEvents(listener, MockBukkit.createMockPlugin());

        player = server.addPlayer("Steve");
        final String uuid = player.getUniqueId().toString();
        client = new Client(1, new Gamer(1, uuid), uuid, "Steve", Rank.PLAYER);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Quitting out of combat with nothing valuable is safe, and the quit message says so")
    void aCalmQuitIsSafe() {
        final ClientQuitEvent quit = new ClientQuitEvent(client, player);

        listener.onClientQuit(quit);

        assertTrue(keys(quit.getQuitMessage()).contains("core.combatlog.status.safe"));
        verify(logs, never()).createCombatLog(eq(player), anyLong());
    }

    @Test
    @DisplayName("Quitting in combat is unsafe and leaves a combat log for ten seconds")
    void aCombatQuitLeavesALog() {
        client.getGamer().setLastDamaged(System.currentTimeMillis());
        doNotSpawn();
        final ClientQuitEvent quit = new ClientQuitEvent(client, player);
        final long before = System.currentTimeMillis();

        listener.onClientQuit(quit);

        assertTrue(keys(quit.getQuitMessage()).contains("core.combatlog.status.unsafe"));
        final ArgumentCaptor<Long> expiry = ArgumentCaptor.forClass(Long.class);
        verify(logs).createCombatLog(eq(player), expiry.capture());
        assertTrue(expiry.getValue() >= before + 10_000 && expiry.getValue() < before + 11_000);
    }

    @Test
    @DisplayName("Carrying a valuable makes the quit unsafe, and the log then lasts as long again as the epoch")
    void valuablesMakeAQuitUnsafe() {
        player.getInventory().addItem(new ItemStack(Material.TNT));
        doNotSpawn();
        final long before = System.currentTimeMillis();

        listener.onClientQuit(new ClientQuitEvent(client, player));

        // The duration is set to the current time, so the expiry lands decades away
        final ArgumentCaptor<Long> expiry = ArgumentCaptor.forClass(Long.class);
        verify(logs).createCombatLog(eq(player), expiry.capture());
        assertTrue(expiry.getValue() >= 2 * before);
    }

    @Test
    @DisplayName("Staff and players in creative or spectator always quit safely, and nothing happens with combat logs off")
    void someQuitsAreAlwaysSafe() {
        client.getGamer().setLastDamaged(System.currentTimeMillis());
        player.setGameMode(GameMode.CREATIVE);
        listener.onClientQuit(new ClientQuitEvent(client, player));
        player.setGameMode(GameMode.SURVIVAL);
        final String uuid = player.getUniqueId().toString();
        final Client admin = new Client(2, new Gamer(2, uuid), uuid, "Steve", Rank.ADMIN);
        admin.getGamer().setLastDamaged(System.currentTimeMillis());
        listener.onClientQuit(new ClientQuitEvent(admin, player));
        verify(logs, never()).createCombatLog(eq(player), anyLong());

        when(config.get()).thenReturn(config(false, List.of()));
        final ClientQuitEvent off = new ClientQuitEvent(client, player);
        final Component message = off.getQuitMessage();
        listener.onClientQuit(off);
        assertEquals(message, off.getQuitMessage());
    }

    @Test
    @DisplayName("A combat log sheep can't be hurt, clicking it hands it over, and it goes when it expires or its owner returns")
    void theSheepIsHandled() {
        final Sheep sheep = (Sheep) player.getWorld().spawnEntity(player.getLocation(), EntityType.SHEEP);
        final CombatLog log = mock(CombatLog.class);
        final UUID owner = UUID.randomUUID();
        when(log.getCombatLogSheep()).thenReturn(sheep);
        when(log.getOwner()).thenReturn(owner);
        logs.addObject(owner.toString(), log);

        final DamageEvent hit = new DamageEvent(sheep, player, player, mock(DamageSource.class),
                melee(), 2.0);
        listener.onCombatLogDamage(hit);
        assertTrue(hit.isCancelled());

        listener.onInteractCombatLog(new PlayerInteractEntityEvent(player, sheep, EquipmentSlot.OFF_HAND));
        verify(log, never()).onClicked(eq(player), any(), any());
        listener.onInteractCombatLog(new PlayerInteractEntityEvent(player, sheep, EquipmentSlot.HAND));
        verify(log).onClicked(eq(player), any(), any());
        assertTrue(logs.getObjects().isEmpty());

        logs.addObject(owner.toString(), log);
        listener.onCombatLogExpire();
        assertFalse(logs.getObjects().isEmpty(), "not expired yet");
        when(log.hasExpired()).thenReturn(true);
        listener.onCombatLogExpire();
        assertTrue(logs.getObjects().isEmpty());

        logs.addObject(player.getUniqueId().toString(), log);
        listener.onLoggerReturn(new PlayerJoinEvent(player, Component.empty()));
        assertTrue(logs.getObjects().isEmpty());
    }

    private void doNotSpawn() {
        // The real log spawns a sheep through the server internals, which MockBukkit has none of
        doNothing().when(logs).createCombatLog(eq(player), anyLong());
    }

    private static CombatConfig config(boolean enabled, List<String> valuables) {
        return new CombatConfig(true, true, false, 0.1, 0.1, enabled, valuables, false, 1.1, 1.5, false);
    }

    private static List<String> keys(Component component) {
        final List<String> keys = new ArrayList<>();
        collect(component, keys);
        return keys;
    }

    private static void collect(Component component, List<String> keys) {
        if (component instanceof TranslatableComponent translatable) {
            keys.add(translatable.key());
            translatable.arguments().forEach(argument -> collect(argument.asComponent(), keys));
        }
        component.children().forEach(child -> collect(child, keys));
    }

    private static DamageCause melee() {
        return new ConstructorGraph(Map.of()).get(DamageCauseRegistry.class).fromVanilla(EntityDamageEvent.DamageCause.ENTITY_ATTACK);
    }
}
