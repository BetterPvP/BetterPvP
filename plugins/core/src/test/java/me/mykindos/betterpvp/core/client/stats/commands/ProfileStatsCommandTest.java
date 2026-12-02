package me.mykindos.betterpvp.core.client.stats.commands;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The developer command that fills players with a season's worth of stats to profile reading them: who it targets,
 * how its arguments are checked, and what it writes.
 */
class ProfileStatsCommandTest {

    private static final Realm REALM = new Realm(7, new Server(7, "clans-1"),
            new Season(3, "Season 3", LocalDate.of(2026, 9, 1)));

    private ServerMock server;
    private Realm realmBefore;
    private final Map<UUID, Client> clients = new HashMap<>();
    private ProfileStatsCommand command;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        realmBefore = Core.getCurrentRealm();
        Core.setCurrentRealm(REALM);
        final ClientManager manager = mock(ClientManager.class);
        when(manager.search()).thenReturn(new SearchEngineBase<>(id -> Optional.ofNullable(clients.get(id)),
                id -> Optional.empty(), name -> Optional.empty()));
        command = new ProfileStatsCommand(manager);
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(realmBefore);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Run by a player with no arguments, it fills that player's stats across fifteen realms and reports it")
    void aPlayerProfilesThemselves() {
        final PlayerMock player = join("Steve");

        command.execute(player, client(player));

        final Client client = client(player);
        assertEquals(250L + REALM.getId(),
                client.getStatContainer().getStats().get(StatFilterType.REALM, REALM, ClientStat.PLAYER_KILLS));
        assertTrue(client.getStatContainer().getStats().getStatsOfPeriod(StatFilterType.ALL, null).size() > 1_000);
        assertEquals(List.of("core.command.stats.profilestats.seeded", "core.command.stats.profilestats.read_phase",
                "core.command.stats.profilestats.hot_data"), keys(player));
    }

    @Test
    @DisplayName("A number on its own multiplies how much a player seeds for themselves, and the console can't do that")
    void aMultiplier() {
        final PlayerMock player = join("Steve");
        final PlayerMock other = join("Alex");

        command.execute(player, client(player), "2");
        command.execute(other, client(other));

        assertTrue(size(player) > size(other));
        assertEquals(List.of("core.command.stats.profilestats.console_target"), console("3"));
    }

    @Test
    @DisplayName("Another player is named, or everyone with all")
    void targets() {
        final PlayerMock steve = join("Steve");
        final PlayerMock alex = join("Alex");

        assertEquals("core.command.stats.profilestats.seeded", console("Steve", "1").getFirst());
        assertTrue(size(steve) > 0);
        assertEquals(0, size(alex));

        console("all");
        assertTrue(size(alex) > 0);
    }

    @Test
    @DisplayName("The console needs a target, an unknown name or nobody online is reported, and too many arguments show usage")
    void badArguments() {
        assertEquals(List.of("core.command.stats.profilestats.usage", "core.command.stats.profilestats.examples"), console());
        assertEquals(List.of("core.command.stats.profilestats.no_players"), console("all"));
        assertEquals(List.of("core.command.stats.profilestats.player_not_found"), console("Nobody"));
        assertEquals(List.of("core.command.stats.profilestats.usage", "core.command.stats.profilestats.examples"),
                console("a", "b", "c"));
    }

    @Test
    @DisplayName("Only developers may run it, and its first argument completes player names")
    void rankAndCompletion() {
        assertEquals(Rank.DEVELOPER, command.getRequiredRank());
        assertEquals("profilestats", command.getName());
        assertTrue(command.getAliases().contains("seedprofilestats"));
        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
    }

    private PlayerMock join(String name) {
        final PlayerMock player = server.addPlayer(name);
        final String id = player.getUniqueId().toString();
        clients.put(player.getUniqueId(), new Client(1, new Gamer(1, id), id, name, Rank.DEVELOPER));
        return player;
    }

    private Client client(PlayerMock player) {
        return clients.get(player.getUniqueId());
    }

    private int size(PlayerMock player) {
        return client(player).getStatContainer().getStats().getStatsOfPeriod(StatFilterType.ALL, null).size();
    }

    private List<String> console(String... args) {
        // A plain sender rather than MockBukkit's console, whose message queue doesn't keep Adventure messages
        final CommandSender console = mock(ConsoleCommandSender.class);
        command.execute(console, args);
        final ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        verify(console, atLeast(0)).sendMessage(sent.capture());
        return sent.getAllValues().stream().map(ProfileStatsCommandTest::translationKey).filter(Objects::nonNull).toList();
    }

    private static List<String> keys(PlayerMock player) {
        final List<String> keys = new ArrayList<>();
        Component message;
        while ((message = player.nextComponentMessage()) != null) {
            final String key = translationKey(message);
            if (key != null) {
                keys.add(key);
            }
        }
        return keys;
    }

    /** The message's own translation key: the first one in the message that isn't the prefix. */
    private static String translationKey(Component component) {
        if (component instanceof TranslatableComponent translatable && !translatable.key().startsWith("core.prefix")) {
            return translatable.key();
        }
        for (Component child : component.children()) {
            final String key = translationKey(child);
            if (key != null) {
                return key;
            }
        }
        return null;
    }
}
