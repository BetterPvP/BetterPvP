package me.mykindos.betterpvp.core.client.punishments.commands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.punishments.Punishment;
import me.mykindos.betterpvp.core.client.punishments.PunishmentHandler;
import me.mykindos.betterpvp.core.client.punishments.PunishmentRepository;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
import me.mykindos.betterpvp.core.client.punishments.rules.Rule;
import me.mykindos.betterpvp.core.client.punishments.rules.RuleManager;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.inventory.Inventory;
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
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The punishment commands staff and players type: /punish opens the punish menu for a lower-ranked player, the history
 * commands list a player's punishments in chat or a menu, and a custom punishment from the console has no punisher.
 */
class PunishmentCommandsTest {

    private static final int FIRST_LISTED = 10;

    private final Rule custom = new Rule("CUSTOM", List.of(), "other", List.of("Custom"), Material.PAPER);
    private ServerMock server;
    private PlayerMock staff;
    private Client staffClient;
    private Client target;
    private Core core;
    private ClientManager clients;
    private SearchEngineBase<Client> search;
    private PunishmentHandler handler;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        staff = server.addPlayer("Staff");
        staffClient = client(staff.getUniqueId(), "Staff", Rank.ADMIN);
        target = client(UUID.randomUUID(), "Alex", Rank.PLAYER);
        core = mock(Core.class);
        // Enabled, so menus are handed to the main thread as on a live server
        when(core.isEnabled()).thenReturn(true);
        clients = mock(ClientManager.class);
        search = mock(SearchEngineBase.class);
        when(clients.search()).thenReturn(search);
        when(search.offline("Alex")).thenReturn(CompletableFuture.completedFuture(Optional.of(target)));
        when(search.offline("Nobody")).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(search.offline(nullable(UUID.class))).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(search.offline(staff.getUniqueId())).thenReturn(CompletableFuture.completedFuture(Optional.of(staffClient)));
        handler = mock(PunishmentHandler.class);
        when(handler.getClientManager()).thenReturn(clients);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("/punish needs a player and a reason, a player that exists, and a lower rank, then opens the punish menu")
    void punishOpensTheMenu() {
        final PunishCommand punish = new PunishCommand(core, clients, handler);

        punish.execute(staff, staffClient, "Alex");
        assertEquals("core.command.punish.usage", key(staff.nextComponentMessage()));
        punish.execute(staff, staffClient, "Nobody", "x");
        awaitMessage("core.command.punish.client.not_found");
        punish.execute(staff, client(UUID.randomUUID(), "Helper", Rank.PLAYER), "Alex", "x");
        awaitMessage("core.command.punish.rank.too_high");

        punish.execute(staff, staffClient, "Alex", "flying", "around");
        final Inventory shown = awaitMenu();

        assertEquals(45, shown.getSize());
        assertEquals("punish", punish.getName());
        assertEquals("core.command.punish.description", punish.getDescription());
        assertEquals("PLAYER", punish.getArgumentType(1));
        assertEquals("NONE", punish.getArgumentType(2));
    }

    @Test
    @DisplayName("A player's own history lists their punishments, the active one first")
    void ownHistory() {
        final long now = System.currentTimeMillis();
        final Client self = client(staff.getUniqueId(), "Staff", Rank.PLAYER);
        self.getPunishments().add(punishment(self, now - 120_000, now - 60_000, null));
        self.getPunishments().add(punishment(self, now - 10_000, now + 60_000, staff.getUniqueId()));
        final PlayerPunishmentHistoryCommand history = new PlayerPunishmentHistoryCommand(core, handler);

        history.execute(staff, self);
        final Inventory shown = awaitMenu();

        // The active punishment glows, the expired one doesn't
        assertTrue(shown.getItem(FIRST_LISTED).getItemMeta().getEnchantmentGlintOverride());
        assertEquals(Material.PAPER, shown.getItem(FIRST_LISTED + 1).getType());
        assertEquals("punishmenthistory", history.getName());
        assertTrue(history.getAliases().contains("ph"));
        assertEquals("core.command.player-punishment-history.description", history.getDescription());
    }

    @Test
    @DisplayName("Staff can look up another player's history, and a player that doesn't exist opens nothing")
    void staffLooksUpHistory() {
        final long now = System.currentTimeMillis();
        target.getPunishments().add(punishment(target, now, -1, staff.getUniqueId()));
        final PlayerPunishmentHistoryCommand history = new PlayerPunishmentHistoryCommand(core, handler);

        history.execute(staff, staffClient, "Nobody");
        history.execute(staff, staffClient, "Alex");
        final Inventory shown = awaitMenu();

        assertEquals(Material.PAPER, shown.getItem(FIRST_LISTED).getType());
    }

    @Test
    @DisplayName("/punish history prints each punishment with who gave it, from the console as well as in game")
    void historyInChat() {
        final long now = System.currentTimeMillis();
        target.getPunishments().add(punishment(target, now - 1_000, now + 60_000, staff.getUniqueId()));
        target.getPunishments().add(punishment(target, now - 1_000, -1, null));
        final PunishmentHistoryCommand history = new PunishmentHistoryCommand(core, clients, handler);
        final ConsoleCommandSender console = mock(ConsoleCommandSender.class);

        history.execute(console, new String[0]);
        history.execute(console, new String[]{"Nobody"});
        history.execute(console, new String[]{"Alex"});
        final ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        eventually(() -> mockingDetails(console).getInvocations().size() >= 5);
        verify(console, atLeastOnce()).sendMessage(sent.capture());
        final List<String> keys = sent.getAllValues().stream().map(PunishmentCommandsTest::key).toList();
        assertTrue(keys.contains("core.command.punishment.history.usage"), keys.toString());
        assertTrue(keys.contains("core.command.punishment.client.not_found"), keys.toString());
        assertTrue(keys.contains("core.command.punishment.history.header"), keys.toString());

        history.execute(staff, staffClient);
        assertEquals("core.command.punishment.history.usage", key(staff.nextComponentMessage()));
        history.execute(staff, staffClient, "Nobody");
        awaitMessage("core.command.punishment.client.not_found");
        history.execute(staff, staffClient, "Alex");
        awaitMessage("core.command.punishment.history.header");
        assertEquals("history", history.getName());
        assertEquals("PLAYER", history.getArgumentType(1));
        assertEquals("NONE", history.getArgumentType(2));
    }

    @Test
    @DisplayName("A custom punishment from the console has no punisher, can't touch an admin, and reads every time unit")
    void customFromTheConsole() {
        final RuleManager rules = mock(RuleManager.class);
        when(rules.getObject("CUSTOM")).thenReturn(Optional.of(custom));
        final PunishmentRepository repository = mock(PunishmentRepository.class);
        final PunishmentCustomCommand command = new PunishmentCustomCommand(clients, rules, repository);
        final ConsoleCommandSender console = mock(ConsoleCommandSender.class);
        final Client admin = client(UUID.randomUUID(), "Boss", Rank.ADMIN);
        when(search.offline("Boss")).thenReturn(CompletableFuture.completedFuture(Optional.of(admin)));

        command.execute(console, new String[]{"warn", "Alex", "1"});
        command.execute(console, new String[]{"warn", "Nobody", "1", "d", "x"});
        command.execute(console, new String[]{"warn", "Boss", "1", "d", "x"});
        command.execute(staff, client(UUID.randomUUID(), "Helper", Rank.PLAYER), "warn", "Alex", "1", "d", "x");
        awaitMessage("core.command.punishment.rank.too_high");

        // An unknown unit reads the number as milliseconds
        final List<String> units = List.of("s", "m", "h", "d", "w", "mo", "y", "fortnights");
        units.forEach(unit -> command.execute(console, new String[]{"mute", "Alex", "1", unit, "spam"}));
        // Staff are told last, once the punishment is saved
        eventually(() -> mockingDetails(clients).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("sendMessageToRank")).count() == units.size());

        // The commands run off the main thread side by side, so compare the lengths in order of size
        final ArgumentCaptor<Punishment> saved = ArgumentCaptor.forClass(Punishment.class);
        verify(repository, times(units.size())).save(saved.capture());
        final List<Long> given = new ArrayList<>();
        for (Punishment punishment : saved.getAllValues()) {
            assertNull(punishment.getPunisher());
            // Rounded to the second, since the expiry is taken a moment before the apply time
            given.add(Math.round((punishment.getExpiryTime() - punishment.getApplyTime()) / 1_000.0) * 1_000);
        }
        given.sort(null);
        assertEquals(List.of(0L, 1_000L, 60_000L, 3_600_000L, 86_400_000L, 604_800_000L, 2_592_000_000L,
                31_536_000_000L), given);
        verify(clients, times(units.size())).sendMessageToRank(eq("Punish"), any(), eq(Rank.TRIAL_MOD));
        assertTrue(admin.getPunishments().isEmpty());
        assertEquals(List.of("Staff"), command.processTabComplete(staff, new String[]{"mute", "st"}));
        assertTrue(command.processTabComplete(staff, new String[]{}).isEmpty());
        assertTrue(command.processTabComplete(staff, new String[]{"mute", "Staff", "1"}).isEmpty());
    }

    @Test
    @DisplayName("A punishment describes itself as active, permanent, revoked or expired, naming who gave and revoked it")
    void punishmentInformation() {
        final long now = System.currentTimeMillis();
        final Punishment timed = punishment(target, now - 1_000, now + 3_600_000, staff.getUniqueId());
        final Punishment permanent = punishment(target, now - 1_000, -1, null);
        final Punishment expired = punishment(target, now - 120_000, now - 60_000, null);
        final Punishment revoked = punishment(target, now - 120_000, now + 3_600_000, staff.getUniqueId());
        revoked.setRevoker(staff.getUniqueId());
        revoked.setRevokeTime(now - 1_000);
        revoked.setRevokeReason("appealed");

        assertEquals("core.punishment.information.active", key(timed.getInformation()));
        assertEquals("core.punishment.information.no_longer", key(expired.getInformation()));
        assertTrue(plain(timed.getPunishmentInformation(clients)).endsWith("Staff"));
        assertTrue(plain(permanent.getPunishmentInformation(clients)).endsWith("SERVER"));
        assertTrue(plain(expired.getPunishmentInformation(clients)).startsWith("E "));
        assertTrue(plain(revoked.getPunishmentInformation(clients)).startsWith("R Staff"));

        assertTrue(revoked.getItemView("Staff", null, true).get().lore().size()
                > revoked.getItemView(null, null, false).get().lore().size());
        assertTrue(permanent.getItemView(null, null, true).get().getItemMeta().getEnchantmentGlintOverride());
        verify(clients, never()).sendMessageToRank(any(), any(), any());
    }

    private Punishment punishment(Client who, long applied, long expires, UUID punisher) {
        return new Punishment(applied ^ expires, who.getId(), who.getUniqueId(), PunishmentTypes.MUTE, custom, applied,
                expires, "spam", punisher);
    }

    private Inventory awaitMenu() {
        final Inventory[] shown = new Inventory[1];
        eventually(() -> {
            server.getScheduler().performOneTick();
            try {
                shown[0] = MenuWindows.shown(staff);
                return true;
            } catch (IllegalStateException notYet) {
                return false;
            }
        });
        return shown[0];
    }

    private void awaitMessage(String expected) {
        eventually(() -> staff.nextComponentMessage() instanceof Component message && expected.equals(key(message)));
    }

    private static void eventually(BooleanSupplier condition) {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("timed out waiting");
            }
            Thread.onSpinWait();
        }
    }

    private static Client client(UUID id, String name, Rank rank) {
        return new Client(id.getLeastSignificantBits(), new Gamer(1, id.toString()), id.toString(), name, rank);
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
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
}
