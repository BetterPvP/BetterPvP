package me.mykindos.betterpvp.core.client;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.properties.ClientPropertyUpdateEvent;
import me.mykindos.betterpvp.core.client.events.ClientRankUpdateEvent;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.punishments.Punishment;
import me.mykindos.betterpvp.core.client.punishments.PunishmentTypes;
import me.mykindos.betterpvp.core.client.properties.ClientProperty;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A player's network-wide record: rank checks and changes, the tag shown in chat, the punishment that applies, and
 * copying another server's copy over this one.
 */
class ClientTest {

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final List<Object> events = new ArrayList<>();
    private final UUID uuid = UUID.randomUUID();
    private Client client;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        final Core core = mock(Core.class);
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
        server.getPluginManager().registerEvents(new Recorder(), MockBukkit.createMockPlugin());
        client = new Client(1, new Gamer(1, uuid.toString()), uuid.toString(), "Steve", Rank.HELPER);
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("A rank covers every rank at or below it")
    void hasRankIsAtLeast() {
        assertTrue(client.hasRank(Rank.PLAYER));
        assertTrue(client.hasRank(Rank.HELPER));
        assertFalse(client.hasRank(Rank.TRIAL_MOD));
    }

    @Test
    @DisplayName("Changing rank announces the old and new rank, and setting the same rank announces nothing")
    void aRankChangeIsAnnounced() {
        client.setRank(Rank.HELPER);
        assertTrue(events.isEmpty());

        client.setRank(Rank.ADMIN);

        assertEquals(Rank.ADMIN, client.getRank());
        final ClientRankUpdateEvent event = (ClientRankUpdateEvent) events.getFirst();
        assertEquals(Rank.HELPER, event.getOldRank());
        assertEquals(Rank.ADMIN, event.getNewRank());
    }

    @Test
    @DisplayName("Changing a property announces the key with its new and old value")
    void aPropertyChangeIsAnnounced() {
        client.saveProperty("CHAT_ENABLED", true);
        client.saveProperty("CHAT_ENABLED", false);

        final ClientPropertyUpdateEvent last = (ClientPropertyUpdateEvent) events.getLast();
        assertEquals("CHAT_ENABLED", last.getProperty());
        assertEquals(false, last.getNewValue());
        assertEquals(true, last.getOldValue());
    }

    @Test
    @DisplayName("The tag is the long one unless the player chose another, and a plain player has none")
    void theTagFollowsTheChosenStyle() {
        assertEquals(Rank.HELPER.getTag(Rank.ShowTag.LONG, false), client.getTag(false));

        client.getProperties().getMap().put(ClientProperty.SHOW_TAG.name(), Rank.ShowTag.SHORT.name());
        assertEquals(Rank.HELPER.getTag(Rank.ShowTag.SHORT, true), client.getTag(true));

        client.getProperties().getMap().put(ClientProperty.SHOW_TAG.name(), Rank.ShowTag.NONE.name());
        assertEquals(Component.empty(), client.getTag(false));

        client.getProperties().getMap().put(ClientProperty.SHOW_TAG.name(), Rank.ShowTag.LONG.name());
        client.setRank(Rank.PLAYER);
        assertEquals(Component.empty(), client.getTag(false));
    }

    @Test
    @DisplayName("A permanent punishment wins over any timed one, and otherwise the one that ends last applies")
    void theStrongestActivePunishmentApplies() {
        final long now = System.currentTimeMillis();
        final Punishment shortMute = punishment(1, now + 60_000);
        final Punishment longMute = punishment(2, now + 600_000);
        final Punishment expired = punishment(3, now - 1_000);
        client.getPunishments().addAll(List.of(shortMute, expired, longMute));

        assertSame(longMute, client.getPunishment(PunishmentTypes.MUTE).orElseThrow());

        final Punishment permanent = punishment(4, -1);
        client.getPunishments().add(permanent);
        assertSame(permanent, client.getPunishment(PunishmentTypes.MUTE).orElseThrow());

        permanent.setRevokeTime(now - 1);
        assertSame(longMute, client.getPunishment(PunishmentTypes.MUTE).orElseThrow());
    }

    @Test
    @DisplayName("Punishments are looked up by type name, spaces and underscores ignored, and an unknown name has none")
    void punishmentsByName() {
        client.getPunishments().add(punishment(1, -1));

        assertTrue(client.hasPunishment("mute"));
        assertTrue(client.hasPunishment(PunishmentTypes.MUTE));
        assertFalse(client.hasPunishment(PunishmentTypes.BAN));
        assertFalse(client.hasPunishment("no such punishment"));
    }

    @Test
    @DisplayName("Copying takes the other copy's state, but a client stays online if either copy was")
    void copyTakesTheOtherState() {
        final Client other = new Client(1, new Gamer(1, uuid.toString()), uuid.toString(), "Alex", Rank.ADMIN);
        other.getProperties().getMap().put("CHAT_ENABLED", false);
        other.getGamer().getProperties().getMap().put("BALANCE", 40);
        other.getPunishments().add(punishment(1, -1));
        other.getIgnores().add(UUID.randomUUID());
        other.setAdministrating(true);
        client.setOnline(true);
        client.getProperties().getMap().put("OLD", 1);

        client.copy(other);

        assertEquals("Alex", client.getName());
        assertEquals(Rank.ADMIN, client.getRank());
        assertTrue(client.isAdministrating());
        assertTrue(client.isOnline());
        assertNull(client.getProperties().getMap().get("OLD"));
        assertEquals(false, client.getProperties().getMap().get("CHAT_ENABLED"));
        assertEquals(40, client.getGamer().getProperties().getMap().get("BALANCE"));
        assertEquals(other.getPunishments(), client.getPunishments());
        assertEquals(other.getIgnores(), client.getIgnores());
        assertNotEquals(other.getPunishments(), List.of());
    }

    @Test
    @DisplayName("A client is loaded only while its player is on this server, and clients match by UUID")
    void loadedAndIdentity() {
        assertFalse(client.isLoaded());

        final Client joined = new Client(2, new Gamer(2, server.addPlayer("Joined").getUniqueId().toString()),
                server.getPlayer("Joined").getUniqueId().toString(), "Joined", Rank.PLAYER);

        assertTrue(joined.isLoaded());
        assertEquals(uuid, client.getUniqueId());
        assertEquals("Steve", client.toString());
        assertEquals(client, new Client(9, new Gamer(9, uuid.toString()), uuid.toString(), "Other", Rank.PLAYER));
    }

    @Test
    @DisplayName("Ranks are found by id, and an unknown id has none")
    void ranksById() {
        assertEquals(Rank.MODERATOR, Rank.getRank(4));
        assertNull(Rank.getRank(99));
        assertEquals(Component.empty(), Rank.ADMIN.getTag(null, false));
        assertEquals(Rank.ADMIN.getColor(), Rank.ADMIN.getPlayerNameMouseOver("Steve").color());
    }

    private Punishment punishment(long id, long expiry) {
        return new Punishment(id, 1, uuid, PunishmentTypes.MUTE, null, System.currentTimeMillis(), expiry, "", null);
    }

    public class Recorder implements Listener {

        @EventHandler
        public void onRank(ClientRankUpdateEvent event) {
            events.add(event);
        }

        @EventHandler
        public void onProperty(ClientPropertyUpdateEvent event) {
            events.add(event);
        }
    }
}
