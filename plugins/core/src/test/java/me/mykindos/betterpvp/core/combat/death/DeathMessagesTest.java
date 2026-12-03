package me.mykindos.betterpvp.core.combat.death;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.combat.CombatConfig;
import me.mykindos.betterpvp.core.combat.cause.DamageCause;
import me.mykindos.betterpvp.core.combat.cause.DamageCauseRegistry;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLog;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogListener;
import me.mykindos.betterpvp.core.combat.damagelog.DamageLogManager;
import me.mykindos.betterpvp.core.combat.death.events.CustomDeathEvent;
import me.mykindos.betterpvp.core.combat.death.events.CustomDeathMessageEvent;
import me.mykindos.betterpvp.core.combat.events.KillContributionEvent;
import me.mykindos.betterpvp.core.config.TypedConfig;
import me.mykindos.betterpvp.core.framework.customtypes.KeyValue;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.locale.TranslationService;
import me.mykindos.betterpvp.core.locale.Translations;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import me.mykindos.betterpvp.core.world.site.Presence;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * What a death says: the damage log remembers who hurt a player and how much, the death message everyone around them
 * reads names the killer, the weapon or the cause, and the victim can open a summary of what killed them.
 */
class DeathMessagesTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private DamageLogManager logs;
    private DamageLogListener logListener;
    private DeathListener deaths;
    private DamageCauseRegistry causes;
    private Presence presence;
    private TypedConfig<CombatConfig> config;
    private PlayerMock killer;
    private PlayerMock victim;
    private Client victimClient;

    @BeforeAll
    static void translations() {
        GlobalTranslator.translator().addSource(TranslationService.translator());
        TranslationService.translator().registerBundle(DeathMessagesTest.class.getClassLoader(), "translations.core");
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final Core core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        presence = mock(Presence.class);
        config = mock(TypedConfig.class);
        when(config.get()).thenReturn(combat(false));
        final ClientManager clients = mock(ClientManager.class);
        final ConstructorGraph graph = new ConstructorGraph(Map.of(Core.class, core, ClientManager.class, clients,
                ItemFactory.class, mock(ItemFactory.class), Presence.class, presence, TypedConfig.class, config));
        logs = graph.get(DamageLogManager.class);
        logListener = graph.get(DamageLogListener.class);
        deaths = graph.get(DeathListener.class);
        causes = graph.get(DamageCauseRegistry.class);
        final var plugin = MockBukkit.createMockPlugin();
        server.getPluginManager().registerEvents(deaths, plugin);
        server.getPluginManager().registerEvents(logListener, plugin);

        killer = server.addPlayer("Killer");
        victim = server.addPlayer("Victim");
        when(presence.around(victim)).thenReturn(List.of(victim, killer));
        final String uuid = victim.getUniqueId().toString();
        victimClient = new Client(7, new Gamer(7, uuid), uuid, "Victim", Rank.PLAYER);
        final SearchEngineBase<Client> search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        when(search.online(victim)).thenReturn(victimClient);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("The log keeps the latest player hit ahead of later environment damage, and sums damage per source")
    void theLogRemembersWhoHurtThem() {
        logs.add(victim, new DamageLog(killer, cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, new String[0]));
        logs.add(victim, new DamageLog(killer, cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 2.0, new String[0]));
        logs.add(victim, new DamageLog(null, cause(EntityDamageEvent.DamageCause.FALL), 7.0, new String[0]));

        assertNull(logs.getLastDamage(victim).getDamager());
        assertSame(killer, logs.getLastDamager(victim).getDamager());
        final List<KeyValue<String, Double>> breakdown = logs.getDamageBreakdown(victim);
        assertEquals("Other", breakdown.get(0).getKey());
        assertEquals(7.0, breakdown.get(0).getValue());
        assertEquals("Killer", breakdown.get(1).getKey());
        assertEquals(6.0, breakdown.get(1).getValue());
        assertTrue(logs.getObject(victim.getUniqueId()).isPresent());
        assertNull(logs.getLastDamager(killer));
        assertTrue(logs.getDamageBreakdown(killer).isEmpty());
    }

    @Test
    @DisplayName("Entries fifteen seconds old are dropped, on read and by the cleanup pass")
    void oldEntriesExpire() throws Exception {
        final DamageLog old = new DamageLog(killer, cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, new String[0]);
        expire(old);
        logs.add(victim, old);
        assertNull(logs.getLastDamage(victim));
        assertTrue(logs.getObject(victim.getUniqueId().toString()).isEmpty());

        final DamageLog stale = new DamageLog(null, cause(EntityDamageEvent.DamageCause.FALL), 1.0, new String[0]);
        expire(stale);
        logs.add(killer, stale);
        logListener.processDamageLogs();
        assertTrue(logs.getObjects().isEmpty());
    }

    @Test
    @DisplayName("The death summary lists each source with its damage, its reason and how long before the death it was")
    void theSummaryListsEachSource() {
        final ConcurrentLinkedDeque<DamageLog> queue = new ConcurrentLinkedDeque<>();
        queue.add(new DamageLog(killer, cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 4.0, new String[]{"Backstab"}));
        queue.add(new DamageLog(null, cause(EntityDamageEvent.DamageCause.FALL), 3.0, new String[0]));

        logs.showDamageSummary(System.currentTimeMillis() + 2_000, victim, killer, queue);
        final String summary = render(killer.nextComponentMessage());
        assertTrue(summary.contains("Victim"), summary);
        assertTrue(summary.contains("Killer [4] [Backstab] [2.0"), summary);
        assertTrue(summary.contains(cause(EntityDamageEvent.DamageCause.FALL).getDisplayName() + " [3] [2.0"), summary);

        logs.showDamageSummary(System.currentTimeMillis(), victim, killer, new ConcurrentLinkedDeque<>());
        final String none = render(killer.nextComponentMessage());
        assertTrue(none.endsWith(render(Translations.component("core.damage.summary.none"))), none);
    }

    @Test
    @DisplayName("A player killed by a player with an empty hand is reported to everyone around, with the damage breakdown")
    void aPlayerKillIsAnnounced() {
        logs.add(victim, new DamageLog(killer, cause(EntityDamageEvent.DamageCause.ENTITY_ATTACK), 20.0, new String[0]));

        victim.setHealth(0);

        assertTrue(messages(killer).stream().anyMatch(line -> line.endsWith("Victim was killed by Killer.")), messages(killer).toString());
        final List<String> toVictim = messages(victim);
        assertTrue(toVictim.stream().anyMatch(line -> line.endsWith("Victim was killed by Killer.")), toVictim.toString());
        assertTrue(toVictim.stream().anyMatch(line -> line.contains("death summary")), toVictim.toString());
        assertTrue(logs.getObjects().isEmpty(), "the log is cleared after the death");
    }

    @Test
    @DisplayName("Death messages name the reason, the mob, the cause, or just the death")
    void eachKindOfDeathReads() {
        assertEquals("Victim was killed by Killer with Backstab.", message(killer, "Backstab"));

        final Zombie zombie = (Zombie) victim.getWorld().spawnEntity(victim.getLocation(), EntityType.ZOMBIE);
        assertEquals("Victim was killed by a " + zombie.getName() + ".", message(zombie));
        zombie.customName(Component.text("Gravedigger"));
        assertEquals("Victim was killed by Gravedigger.", message(zombie));
        assertEquals("Victim was killed by Lava.", message(null, "Lava"));

        logs.add(victim, new DamageLog(null, cause(EntityDamageEvent.DamageCause.FALL), 7.0, new String[0]));
        assertEquals("Victim was killed by " + cause(EntityDamageEvent.DamageCause.FALL).getDisplayName() + ".", message(null));
        logs.getObjects().clear();
        assertEquals("Victim was killed.", message(null));
    }

    @Test
    @DisplayName("Respawning clears the last time a player was hurt and remembers when they died")
    void respawningResetsCombat() {
        victimClient.getGamer().setLastDamaged(System.currentTimeMillis());

        deaths.onRespawn(new PlayerRespawnEvent(victim, victim.getLocation(), false));

        assertEquals(0, victimClient.getGamer().getLastDamaged());
        assertTrue(victimClient.getGamer().getLastDeath() > 0);
    }

    @Test
    @DisplayName("When enabled, a victim is told how much health their killer had left")
    void theKillersHealthIsShown() {
        logListener.onDeath(new KillContributionEvent(1L, victim, killer, Map.of()));
        assertNull(victim.nextComponentMessage(), "off by default");

        when(config.get()).thenReturn(combat(true));
        killer.setHealth(13.0);
        logListener.onDeath(new KillContributionEvent(1L, victim, killer, Map.of()));
        final String line = render(victim.nextComponentMessage());
        assertTrue(line.contains("Killer has 13.0"), line);
    }

    private String message(LivingEntity by, String... reasons) {
        final CustomDeathEvent death = new CustomDeathEvent(victim);
        death.setKiller(by);
        death.setReason(reasons);
        deaths.onCustomDeath(new CustomDeathMessageEvent(killer, death));
        final String line = render(killer.nextComponentMessage());
        return line.substring(line.indexOf("Victim"));
    }

    private DamageCause cause(EntityDamageEvent.DamageCause vanilla) {
        return causes.fromVanilla(vanilla);
    }

    private static CombatConfig combat(boolean showKillerHealth) {
        return new CombatConfig(true, true, showKillerHealth, 0.1, 0.1, true, List.of(), false, 1.1, 1.5, false);
    }

    private static void expire(DamageLog log) throws ReflectiveOperationException {
        final Field expiry = DamageLog.class.getDeclaredField("expiry");
        expiry.setAccessible(true);
        expiry.setLong(log, System.currentTimeMillis() - 1);
    }

    private static List<String> messages(PlayerMock player) {
        final List<String> lines = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            lines.add(render(message));
        }
        return lines;
    }

    private static String render(Component component) {
        return PLAIN.serialize(Translations.render(component, (Locale) null));
    }
}
