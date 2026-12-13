package me.mykindos.betterpvp.core.command.commands.general;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.chat.network.PrivateMessages;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import me.mykindos.betterpvp.core.client.punishments.Punishment;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.command.commands.admin.NetworkCompletions;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator;
import me.mykindos.betterpvp.core.playerstate.session.PlayerLocator.LocatedPlayer;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineHuman;
import me.mykindos.betterpvp.core.world.site.Presence;
import me.mykindos.betterpvp.core.world.site.Site;
import me.mykindos.betterpvp.core.world.site.SiteRegistry;
import me.mykindos.betterpvp.sessions.PlayerWhereabouts;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Commands every player has: private messages and replies, the player list, and showing the held item in chat.
 */
class PlayerCommandsTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final Map<UUID, Client> clients = new HashMap<>();
    private final ClientManager clientManager = mock(ClientManager.class);
    private final PrivateMessages messages = mock(PrivateMessages.class);

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        when(clientManager.search()).thenAnswer(call -> new SearchEngineBase<>(this::stored, this::stored, this::named));
        when(clientManager.search(any(CommandSender.class))).thenAnswer(call ->
                new SearchEngineHuman<>(call.getArgument(0), this::stored, this::stored, this::named));
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A private message needs a name and words, a muted player can't send one, and each outcome is told")
    void message() {
        final MessageCommand command = new MessageCommand(messages, mock(NetworkCompletions.class));
        final PlayerMock player = join("Steve", Rank.PLAYER);

        command.execute(player, client(player), "Alex");
        assertEquals(List.of("core.command.message.usage"), keys(player));

        answer(PrivateMessages.Outcome.NOT_FOUND, "Nobody");
        command.execute(player, client(player), "Nobody", "hi");
        answer(PrivateMessages.Outcome.SELF, "Steve");
        command.execute(player, client(player), "Steve", "hi");
        answer(PrivateMessages.Outcome.IGNORING, "Alex");
        command.execute(player, client(player), "Alex", "hi");
        answer(PrivateMessages.Outcome.DELIVERED, "Alex");
        command.execute(player, client(player), "Alex", "hello", "there");
        verify(messages).send(player, client(player), "Alex", "hello there");
        assertEquals(List.of("core.command.message.player_not_found", "core.command.message.self",
                "core.command.message.ignored"), keys(player));

        mute(client(player));
        command.execute(player, client(player), "Alex", "hi");
        assertEquals(List.of("core.command.message.muted"), keys(player));
        assertEquals("message", command.getName());
        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
    }

    @Test
    @DisplayName("Completing a message's name lists visible players, and nothing past the name")
    void messageCompletion() {
        final NetworkCompletions completions = mock(NetworkCompletions.class);
        final MessageCommand command = new MessageCommand(messages, completions);
        final PlayerMock player = join("Steve", Rank.PLAYER);
        when(completions.visiblePlayers(player, "A")).thenReturn(List.of("Alex"));

        assertEquals(List.of("Alex"), command.processTabComplete(player, new String[]{"A"}));
        assertEquals(List.of(), command.processTabComplete(player, new String[]{"Alex", "h"}));
    }

    @Test
    @DisplayName("A reply goes to whoever messaged last, and says so when there is nobody, they ignore or have gone")
    void reply() {
        final ReplyCommand command = new ReplyCommand(messages);
        final PlayerMock player = join("Steve", Rank.PLAYER);

        command.execute(player, client(player));
        command.execute(player, client(player), "hi");
        assertEquals(List.of("core.command.reply.usage", "core.command.reply.no_target"), keys(player));

        final UUID last = UUID.randomUUID();
        client(player).putProperty(ClientProperty.LAST_MESSAGED.name(), last, true);
        when(messages.sendTo(player, client(player), last, "back at you"))
                .thenReturn(result(PrivateMessages.Outcome.DELIVERED, "Alex"));
        command.execute(player, client(player), "back", "at", "you");
        assertEquals(List.of(), keys(player));

        when(messages.sendTo(any(), any(), any(), eq("hi"))).thenReturn(result(PrivateMessages.Outcome.IGNORING, "Alex"));
        command.execute(player, client(player), "hi");
        when(messages.sendTo(any(), any(), any(), eq("hi"))).thenReturn(result(PrivateMessages.Outcome.NOT_FOUND, "Alex"));
        command.execute(player, client(player), "hi");
        assertEquals(List.of("core.command.reply.ignored", "core.command.reply.player_not_found"), keys(player));

        mute(client(player));
        command.execute(player, client(player), "hi");
        assertEquals(List.of("core.command.reply.muted"), keys(player));
    }

    @Test
    @DisplayName("Players see the count and who is on each site and elsewhere, and empty sites are left out")
    void listForPlayers() {
        final SiteRegistry registry = mock(SiteRegistry.class);
        final Presence presence = mock(Presence.class);
        final Site busy = mock(Site.class);
        final Site empty = mock(Site.class);
        when(busy.getDisplayName()).thenReturn(Component.text("Spawn"));
        when(registry.all()).thenReturn(List.of(busy, empty));
        final PlayerMock player = join("Steve", Rank.PLAYER);
        final PlayerMock other = join("Alex", Rank.ADMIN);
        when(presence.onSite(busy)).thenReturn(List.of(player, other));
        when(presence.onSite(empty)).thenReturn(List.of());
        when(presence.offSite()).thenReturn(List.of(other));
        when(clientManager.getOnline()).thenReturn(Set.copyOf(clients.values()));

        new ListCommand(clientManager, registry, presence, mock(PlayerLocator.class)).execute(player, client(player));

        final List<Component> lines = messages(player);
        assertEquals(List.of("core.command.list.online_count", "core.command.list.group", "core.command.list.group"),
                lines.stream().map(PlayerCommandsTest::key).toList());
        final String spawn = rendered(lines.get(1));
        assertTrue(spawn.contains("Spawn") && spawn.contains("Steve, Alex"), spawn);
        assertTrue(rendered(lines.get(2)).contains("Alex"));
    }

    @Test
    @DisplayName("Staff see everyone on the network grouped by server, players moving between servers last")
    void listForStaff() {
        final PlayerLocator locator = mock(PlayerLocator.class);
        final PlayerMock staff = join("Mod", Rank.HELPER);
        when(locator.locate()).thenReturn(CompletableFuture.completedFuture(List.of(
                located("Zed", "clans-1"), located("amy", "clans-1"), located("Bob", "hub"), located("Cat", null))));

        new ListCommand(clientManager, mock(SiteRegistry.class), mock(Presence.class), locator).execute(staff, client(staff));

        final List<Component> lines = messages(staff);
        assertEquals(List.of("core.command.list.network_count", "core.command.list.server_group",
                "core.command.list.server_group", "core.command.list.server_group"),
                lines.stream().map(PlayerCommandsTest::key).toList());
        final String clans = rendered(lines.get(1));
        assertTrue(clans.contains("clans-1") && clans.contains("amy, Zed"), clans);
        assertTrue(rendered(lines.get(2)).contains("hub"));
        assertTrue(rendered(lines.get(3)).contains("Cat"));

        when(locator.locate()).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));
        new ListCommand(clientManager, mock(SiteRegistry.class), mock(Presence.class), locator).execute(staff, client(staff));
        assertEquals(List.of("core.command.list.network_failed"), keys(staff));
    }

    @Test
    @DisplayName("Showing an item is held back by its cooldown, and a vanilla item offers no lore pages to complete")
    void showItem() {
        final CooldownManager cooldowns = mock(CooldownManager.class);
        final ItemFactory items = mock(ItemFactory.class);
        when(items.fromItemStack(any(ItemStack.class))).thenReturn(Optional.empty());
        final ShowItemCommand command = new ShowItemCommand(items, cooldowns, mock(Core.class));
        final PlayerMock player = join("Steve", Rank.PLAYER);

        command.execute(player, client(player));

        assertEquals(List.of("core.command.showitem.cooldown"), keys(player));
        verify(cooldowns).use(player, "showitem", 15d, false, true);
        // The held item's hover text is built by the server's item factory, which MockBukkit does not implement
        assertEquals(List.of(), command.processTabComplete(player, new String[]{"1"}));
    }

    private void answer(PrivateMessages.Outcome outcome, String target) {
        when(messages.send(any(), any(), eq(target), anyString())).thenReturn(result(outcome, target));
    }

    private static CompletableFuture<PrivateMessages.Result> result(PrivateMessages.Outcome outcome, String target) {
        return CompletableFuture.completedFuture(new PrivateMessages.Result(outcome, target));
    }

    private static LocatedPlayer located(String name, String label) {
        return new LocatedPlayer(new PlayerWhereabouts(UUID.randomUUID(), name, "proxy-1", label == null ? null : "server"),
                label);
    }

    private static void mute(Client client) {
        client.getPunishments().add(new Punishment(1, client.getId(), client.getUniqueId(), PunishmentTypes.MUTE, null,
                System.currentTimeMillis(), System.currentTimeMillis() + 60_000, "spam", null));
    }

    private Optional<Client> stored(UUID id) {
        return Optional.ofNullable(clients.get(id));
    }

    private Optional<Client> named(String name) {
        return clients.values().stream().filter(c -> c.getName().equalsIgnoreCase(name)).findFirst();
    }

    private PlayerMock join(String name, Rank rank) {
        final PlayerMock player = server.addPlayer(name);
        final String id = player.getUniqueId().toString();
        clients.put(player.getUniqueId(), new Client(1, new Gamer(1, id), id, name, rank));
        return player;
    }

    private Client client(PlayerMock player) {
        return clients.get(player.getUniqueId());
    }

    private static List<Component> messages(PlayerMock player) {
        final List<Component> messages = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            messages.add(message);
        }
        return messages;
    }

    private static List<String> keys(PlayerMock player) {
        return messages(player).stream().map(PlayerCommandsTest::key).filter(key -> key != null).toList();
    }

    private static String rendered(Component component) {
        final StringBuilder text = new StringBuilder(PLAIN.serialize(component));
        collectArguments(component, text);
        return text.toString();
    }

    private static void collectArguments(Component component, StringBuilder text) {
        if (component instanceof TranslatableComponent translatable) {
            translatable.arguments().forEach(argument -> {
                text.append(' ').append(PLAIN.serialize(argument.asComponent()));
                collectArguments(argument.asComponent(), text);
            });
        }
        component.children().forEach(child -> collectArguments(child, text));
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
