package me.mykindos.betterpvp.core.client.punishments;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.network.PlayerChanges;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessage;
import me.mykindos.betterpvp.core.client.offlinemessages.OfflineMessagesHandler;
import me.mykindos.betterpvp.core.client.punishments.commands.PunishmentAddCommand;
import me.mykindos.betterpvp.core.client.punishments.commands.PunishmentCustomCommand;
import me.mykindos.betterpvp.core.client.punishments.commands.PunishmentRemoveCommand;
import me.mykindos.betterpvp.core.client.punishments.rules.Rule;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.punishments.types.RevokeType;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.chat.events.ChatSentEvent;
import me.mykindos.betterpvp.core.combat.cause.VanillaDamageCause;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.combat.events.EntityCanHurtEntityEvent;
import me.mykindos.betterpvp.core.config.ExtendedYamlConfiguration;
import me.mykindos.betterpvp.core.database.Database;
import me.mykindos.betterpvp.core.framework.CurrentMode;
import me.mykindos.betterpvp.core.framework.feature.ConstructorGraph;
import me.mykindos.betterpvp.core.framework.feature.TestPostgres;
import me.mykindos.betterpvp.core.logging.PendingLog;
import me.mykindos.betterpvp.core.logging.SubmittedLogs;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.util.TriState;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.event.Event;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.InputStreamReader;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Punishments from the rule to the database and back: the handler escalates by offence, saves the punishment and tells
 * staff, revoking marks it in the database, the listener holds banned, muted, build-locked and PvP-locked players to it,
 * and the add, remove and custom commands check who may punish whom before they do.
 */
class PunishmentsTest {

    private static final AtomicLong IDS = new AtomicLong(8_000);

    private static Database database;

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private Core core;
    private ClientManager clients;
    private SearchEngineBase<Client> search;
    private OfflineMessagesHandler offline;
    private RuleManager rules;
    private PunishmentRepository repository;
    private PunishmentHandler handler;
    private PunishmentListener listener;
    private PlayerMock staff;
    private PlayerMock target;
    private Client staffClient;
    private Client targetClient;

    @BeforeAll
    static void start() {
        database = TestPostgres.create(null, "punishments");
    }

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        core = mock(Core.class);
        when(core.getConfig("rules")).thenReturn(shippedRules());
        when(core.getCurrentMode()).thenReturn(CurrentMode.CLANS);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        clients = mock(ClientManager.class);
        search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        offline = mock(OfflineMessagesHandler.class);
        final ConstructorGraph graph = new ConstructorGraph(Map.of(Core.class, core, Database.class, database,
                ClientManager.class, clients, OfflineMessagesHandler.class, offline,
                PlayerChanges.class, mock(PlayerChanges.class)));
        rules = graph.get(RuleManager.class);
        rules.load(core);
        repository = graph.get(PunishmentRepository.class);
        handler = graph.get(PunishmentHandler.class);
        listener = graph.get(PunishmentListener.class);

        staff = server.addPlayer("Staff");
        target = server.addPlayer("Target");
        staffClient = client(staff, Rank.ADMIN);
        targetClient = client(target, Rank.PLAYER);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("The shipped rules load by key, with the custom rule always there and unknown keys falling back to it")
    void theRulesLoad() {
        final Rule autoclicking = rules.getObject("autoclicking").orElseThrow();
        assertEquals("hacking", autoclicking.getCategory());
        assertEquals(3, autoclicking.getOffensePunishment().size());
        assertSame(PunishmentTypes.BAN, autoclicking.getOffensePunishment().get(0).getKey());
        assertEquals("CUSTOM", rules.getOrCustom("no such rule").getKey());
        assertFalse(rules.getRuleItemList("hacking").isEmpty());
        assertFalse(handler.getApplyPunishmentItemList(staffClient, "hacking", targetClient, "test", null).isEmpty());

        rules.reload(core);
        assertTrue(rules.getObject("autoclicking").isPresent());
        assertSame(PunishmentTypes.MUTE, PunishmentTypes.getPunishmentType("mute"));
        assertSame(PunishmentTypes.PVP_LOCK, PunishmentTypes.getPunishmentType("PVP_LOCK"));
        assertNull(PunishmentTypes.getPunishmentType("exile"));
    }

    @Test
    @DisplayName("Each offence against a rule takes its next punishment, is saved, broadcast and sent to the target offline")
    void punishingEscalatesAndSaves() {
        final Rule rule = rules.getObject("autoclicking").orElseThrow();

        handler.punish(staffClient, targetClient, "clicking fast", rule);
        handler.punish(staffClient, targetClient, "clicking fast again", rule);

        final List<Punishment> punishments = targetClient.getPunishments();
        assertEquals(2, punishments.size());
        assertEquals(30L * 24 * 60 * 60 * 1000, duration(punishments.get(0)), 5_000);
        assertEquals(90L * 24 * 60 * 60 * 1000, duration(punishments.get(1)), 5_000);
        assertTrue(targetClient.hasPunishment(PunishmentTypes.BAN));
        assertTrue(targetClient.hasPunishment("ban"));
        assertTrue(staffMessages().contains("core.command.punishment.broadcast.with_punisher.temp"));
        verify(offline, atLeastOnce()).sendOfflineMessage(eq(target.getUniqueId()), eq(OfflineMessage.Action.PUNISHMENT),
                anyString(), any(Object[].class));

        final List<Punishment> loaded = repository.getPunishmentsForClient(targetClient);
        assertEquals(2, loaded.size());
        final Punishment first = loaded.stream().filter(p -> p.getReason().equals("clicking fast")).findFirst().orElseThrow();
        assertSame(PunishmentTypes.BAN, first.getType());
        assertEquals("Autoclicking", first.getRule().getKey());
        assertEquals(staff.getUniqueId(), first.getPunisher());
        assertTrue(first.isActive());
    }

    @Test
    @DisplayName("A rule whose key has a space comes back from the database as the custom rule")
    void aMultiWordRuleReloadsAsCustom() {
        handler.punish(staffClient, targetClient, "unapproved", rules.getObject("unapproved_mods").orElseThrow());

        // Saved as unapproved_mods, looked up as "unapproved mods", which is not how the rule was registered
        assertEquals("CUSTOM", repository.getPunishmentsForClient(targetClient).getFirst().getRule().getKey());
    }

    @Test
    @DisplayName("Revoking ends the punishment, is saved, and an incorrect one doesn't count towards the next offence")
    void revokingIsSavedAndForgiven() {
        final Rule rule = rules.getObject("autoclicking").orElseThrow();
        handler.punish(staffClient, targetClient, "mistake", rule);
        final Punishment punishment = targetClient.getPunishments().getFirst();

        handler.revoke(punishment, staff.getUniqueId(), RevokeType.INCORRECT, "wrong player");

        assertFalse(punishment.isActive() && System.currentTimeMillis() > punishment.getRevokeTime());
        final Punishment loaded = repository.getPunishmentsForClient(targetClient).getFirst();
        assertEquals(RevokeType.INCORRECT, loaded.getRevokeType());
        assertEquals(staff.getUniqueId(), loaded.getRevoker());
        assertEquals("wrong player", loaded.getRevokeReason());
        assertEquals(30L * 24 * 60 * 60 * 1000, rule.getPunishmentForClient(targetClient).getValue(),
                "the revoked offence is not counted");
    }

    @Test
    @DisplayName("Custom punishments announce permanent, instant and timed punishments differently, with or without a punisher")
    void customPunishmentsAreAnnounced() {
        handler.punish(targetClient, "spam", PunishmentTypes.MUTE, -1);
        handler.punish(staffClient, targetClient, "spam", PunishmentTypes.WARN, 0);
        handler.punish(targetClient, "spam", PunishmentTypes.BUILD_LOCK, 60_000);
        handler.punish(staffClient, targetClient, "spam", PunishmentTypes.PVP_LOCK, -1);
        handler.punish(targetClient, "", PunishmentTypes.WARN, 0);

        final List<String> keys = staffMessages();
        assertTrue(keys.contains("core.command.punishment.broadcast.no_punisher.permanent"), keys.toString());
        assertTrue(keys.contains("core.command.punishment.broadcast.with_punisher.temp"), keys.toString());
        assertTrue(keys.contains("core.command.punishment.broadcast.no_punisher.temp"), keys.toString());
        assertTrue(keys.contains("core.command.punishment.broadcast.with_punisher.permanent"), keys.toString());
        assertTrue(messages(target).contains("core.punishment.staff.reason"));
        assertEquals(5, repository.getPunishmentsForClient(targetClient).size());
        assertEquals("CUSTOM", targetClient.getPunishments().getFirst().getRule().getKey());
    }

    @Test
    @DisplayName("A banned player is turned away at login with the ban's end, and an unbanned one is let in")
    void bansAreEnforcedAtLogin() throws Exception {
        when(search.online(target.getUniqueId())).thenReturn(Optional.of(targetClient));
        final AsyncPlayerPreLoginEvent clean = login();
        listener.onLogin(clean);
        assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, clean.getLoginResult());

        handler.punish(targetClient, "cheating", PunishmentTypes.BAN, 60_000);
        final AsyncPlayerPreLoginEvent timed = login();
        listener.onLogin(timed);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, timed.getLoginResult());

        handler.punish(targetClient, "cheating", PunishmentTypes.BAN, -1);
        final AsyncPlayerPreLoginEvent permanent = login();
        listener.onLogin(permanent);
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, permanent.getLoginResult());
    }

    @Test
    @DisplayName("A muted player can't talk in server chat, and a build-locked one can't place or break")
    void mutesAndBuildLocksBlockThePlayer() {
        when(search.online(target)).thenReturn(targetClient);
        final ChatSentEvent before = new ChatSentEvent(target, targetClient.getGamer().getChatChannel(),
                Component.empty(), Component.text("hi"));
        listener.onChat(before);
        assertFalse(before.isCancelled());

        handler.punish(targetClient, "spam", PunishmentTypes.MUTE, 60_000);
        handler.punish(targetClient, "grief", PunishmentTypes.BUILD_LOCK, 60_000);
        messages(target);
        final ChatSentEvent muted = new ChatSentEvent(target, targetClient.getGamer().getChatChannel(),
                Component.empty(), Component.text("hi"));
        listener.onChat(muted);
        assertTrue(muted.isCancelled());
        assertTrue(messages(target).contains("core.punishment.muted"));

        final Block block = target.getWorld().getBlockAt(0, 64, 0);
        final BlockPlaceEvent place = new BlockPlaceEvent(block, block.getState(), block, new ItemStack(Material.STONE),
                target, true, EquipmentSlot.HAND);
        listener.onPlace(place);
        assertTrue(place.isCancelled());
        final BlockBreakEvent breaking = new BlockBreakEvent(block, target);
        listener.onBreak(breaking);
        assertTrue(breaking.isCancelled());
        assertTrue(messages(target).contains("core.punishment.build_locked_break"));
    }

    @Test
    @DisplayName("In Clans a PvP-locked player can't hurt another player, and expired punishments are announced once")
    void pvpLocksBlockDamageInClans() {
        when(search.online(target)).thenReturn(targetClient);
        handler.punish(targetClient, "abuse", PunishmentTypes.PVP_LOCK, 60_000);

        final DamageEvent hit = new DamageEvent(staff, target, target, mock(DamageSource.class),
                new VanillaDamageCause(EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                        TriState.NOT_SET), 4.0);
        listener.onDamage(hit);
        assertTrue(hit.isCancelled());
        final EntityCanHurtEntityEvent canHurt = new EntityCanHurtEntityEvent(target, staff);
        listener.onCanHurt(canHurt);
        assertEquals(Event.Result.DENY, canHurt.getResult());

        when(core.getCurrentMode()).thenReturn(CurrentMode.CHAMPIONS);
        final EntityCanHurtEntityEvent elsewhere = new EntityCanHurtEntityEvent(target, staff);
        listener.onCanHurt(elsewhere);
        assertTrue(elsewhere.isAllowed());

        when(search.online(staff)).thenReturn(staffClient);
        final Punishment lock = targetClient.getPunishments().getFirst();
        final Punishment ended = new Punishment(1L, targetClient.getId(), target.getUniqueId(), PunishmentTypes.BUILD_LOCK,
                lock.getRule(), System.currentTimeMillis() - 10_000, System.currentTimeMillis() - 1_000, "old", null);
        targetClient.getPunishments().add(ended);
        messages(target);
        listener.onExpiration();
        assertTrue(messages(target).contains("core.punishment.buildlock.expired"));
    }

    @Test
    @DisplayName("Adding a punishment by rule checks the arguments, the rule, the reason and the ranks first")
    void theAddCommandChecksFirst() {
        final PunishmentAddCommand add = command(PunishmentAddCommand.class);
        when(search.offline("Target")).thenReturn(CompletableFuture.completedFuture(Optional.of(targetClient)));
        when(search.offline("Nobody")).thenReturn(CompletableFuture.completedFuture(Optional.empty()));

        add.execute(staff, staffClient, "Target");
        assertTrue(messages(staff).contains("core.command.punishment.add.usage"));
        add.execute(staff, staffClient, "Nobody", "autoclicking", "x");
        awaitMessage(staff, "core.command.punishment.client.not_found");
        add.execute(staff, staffClient, "Target", "nonsense", "x");
        awaitMessage(staff, "core.command.punishment.rule.invalid");
        add.execute(staff, targetClient, "Target", "autoclicking", "x");
        awaitMessage(staff, "core.command.punishment.rank.too_high");

        add.execute(staff, staffClient, "Target", "autoclicking", "clicking", "fast");
        awaitCondition(() -> !targetClient.getPunishments().isEmpty());
        assertEquals("clicking fast", targetClient.getPunishments().getFirst().getReason());

        final ConsoleCommandSender console = mock(ConsoleCommandSender.class);
        add.execute(console, new String[]{"Target", "x-ray", "xray"});
        awaitCondition(() -> targetClient.getPunishments().size() == 2);
        assertNull(targetClient.getPunishments().get(1).getPunisher());

        assertEquals(List.of("autoclicking"), add.processTabComplete(staff, new String[]{"Target", "autoc"}));
        assertEquals(List.of("Target"), add.processTabComplete(staff, new String[]{"Tar"}));
        assertTrue(add.processTabComplete(staff, new String[]{"Target", "autoclicking", "x"}).isEmpty());
    }

    @Test
    @DisplayName("Removing punishments of a type revokes every active one, after checking the revoke type")
    void theRemoveCommandRevokes() {
        final PunishmentRemoveCommand remove = command(PunishmentRemoveCommand.class);
        when(search.offline("Target")).thenReturn(CompletableFuture.completedFuture(Optional.of(targetClient)));

        remove.execute(staff, staffClient, "mute", "Target");
        assertTrue(messages(staff).contains("core.command.punishment.remove.usage"));
        remove.execute(staff, staffClient, "mute", "Target", "nonsense", "x");
        awaitMessage(staff, "core.command.punishment.remove.revoke_type.invalid");
        remove.execute(staff, staffClient, "mute", "Target", "appeal", "x");
        awaitMessage(staff, "core.command.punishment.remove.none_of_type");

        handler.punish(targetClient, "spam", PunishmentTypes.MUTE, 60_000);
        handler.punish(targetClient, "spam", PunishmentTypes.MUTE, 120_000);
        remove.execute(staff, staffClient, "mute", "Target", "appeal", "served", "time");
        awaitMessage(staff, "core.command.punishment.remove.success");
        awaitCondition(() -> repository.getPunishmentsForClient(targetClient).stream()
                .allMatch(p -> p.getRevokeType() == RevokeType.APPEAL));
        assertFalse(targetClient.hasPunishment(PunishmentTypes.MUTE));

        assertEquals(List.of("mute"), remove.processTabComplete(staff, new String[]{"mu"}));
        assertEquals(List.of("appeal"), remove.processTabComplete(staff, new String[]{"mute", "Target", "app"}));
    }

    @Test
    @DisplayName("A custom punishment takes its type, a number and unit or perm, and a reason")
    void theCustomCommandParsesItsTime() {
        final PunishmentCustomCommand custom = command(PunishmentCustomCommand.class);
        when(search.offline("Target")).thenReturn(CompletableFuture.completedFuture(Optional.of(targetClient)));

        custom.execute(staff, staffClient, "mute", "Target");
        assertTrue(messages(staff).contains("core.command.punishment.custom.usage.player"));
        custom.execute(staff, staffClient, "exile", "Target", "1", "d", "x");
        awaitMessage(staff, "core.command.punishment.type.invalid");
        custom.execute(staff, staffClient, "mute", "Target", "soon", "d", "x");
        awaitMessage(staff, "core.command.punishment.time.invalid");
        custom.execute(staff, staffClient, "mute", "Target", "-3", "d", "x");
        awaitMessage(staff, "core.command.punishment.time.positive");
        custom.execute(staff, staffClient, "mute", "Target", "2", "h");
        awaitMessage(staff, "core.command.punishment.reason.required");

        custom.execute(staff, staffClient, "mute", "Target", "2", "h", "being", "rude");
        awaitCondition(() -> targetClient.getPunishments().size() == 1);
        final Punishment timed = targetClient.getPunishments().getFirst();
        assertEquals(2L * 60 * 60 * 1000, timed.getExpiryTime() - timed.getApplyTime(), 5_000);
        assertEquals("being rude", timed.getReason());

        custom.execute(staff, staffClient, "ban", "Target", "perm", "cheating");
        awaitCondition(() -> targetClient.getPunishments().size() == 2);
        assertEquals(-1, targetClient.getPunishments().get(1).getExpiryTime());
        assertEquals(List.of("mute"), custom.processTabComplete(staff, new String[]{"mu"}));
    }

    @Test
    @DisplayName("Punishing and revoking, by hand or by command, leave a console line and nothing for the database log")
    void punishingWritesNoDatabaseLog() {
        when(search.offline("Target")).thenReturn(CompletableFuture.completedFuture(Optional.of(targetClient)));

        try (SubmittedLogs logs = SubmittedLogs.capture()) {
            handler.punish(staffClient, targetClient, "clicking", rules.getObject("autoclicking").orElseThrow());
            handler.punish(targetClient, "spam", PunishmentTypes.WARN, 0);
            command(PunishmentAddCommand.class).execute(staff, staffClient, "Target", "x-ray", "xray");
            awaitCondition(() -> targetClient.getPunishments().size() == 3);
            command(PunishmentCustomCommand.class).execute(staff, staffClient, "mute", "Target", "2", "h", "rude");
            awaitCondition(() -> targetClient.getPunishments().size() == 4);
            command(PunishmentRemoveCommand.class).execute(staff, staffClient, "mute", "Target", "appeal", "served");
            // The command logs before it revokes, so the mute ending means its line was submitted
            awaitCondition(() -> !targetClient.hasPunishment(PunishmentTypes.MUTE));

            final List<PendingLog> punished = logs.startingWith("Target was ");
            final List<PendingLog> revoked = logs.startingWith("Target had 1 Mute revoked by Staff");
            assertEquals(4, punished.size(), punished.toString());
            assertEquals(1, revoked.size());
            assertEquals(List.of(), Stream.concat(punished.stream(), revoked.stream())
                    .filter(SubmittedLogs::keptInDatabase).toList());
        }
    }

    private <T> T command(Class<T> type) {
        return new ConstructorGraph(Map.of(ClientManager.class, clients, RuleManager.class, rules,
                PunishmentRepository.class, repository)).get(type);
    }

    private static long duration(Punishment punishment) {
        return punishment.getExpiryTime() - punishment.getApplyTime();
    }

    private AsyncPlayerPreLoginEvent login() throws Exception {
        return new AsyncPlayerPreLoginEvent("Target", InetAddress.getLoopbackAddress(), target.getUniqueId());
    }

    private Client client(PlayerMock player, Rank rank) {
        final long id = IDS.incrementAndGet();
        final String uuid = player.getUniqueId().toString();
        database.getDslContext().execute("INSERT INTO clients (id, uuid, name) VALUES (?, ?, ?)", id, uuid, player.getName());
        return new Client(id, new Gamer(id, uuid), uuid, player.getName(), rank);
    }

    private List<String> staffMessages() {
        return messages(staff);
    }

    private static List<String> messages(PlayerMock player) {
        final List<String> keys = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final String key = key(message);
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
    }

    private static void awaitMessage(PlayerMock player, String key) {
        final List<String> seen = new ArrayList<>();
        awaitCondition(() -> {
            seen.addAll(messages(player));
            return seen.contains(key);
        });
    }

    private static void awaitCondition(BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 10_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Timed out");
            }
            Thread.onSpinWait();
        }
    }

    private static String key(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = key(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }

    private static ExtendedYamlConfiguration shippedRules() throws Exception {
        final ExtendedYamlConfiguration config = new ExtendedYamlConfiguration();
        try (var in = PunishmentsTest.class.getClassLoader().getResourceAsStream("configs/rules.yml")) {
            config.load(new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8));
        }
        return config;
    }
}
