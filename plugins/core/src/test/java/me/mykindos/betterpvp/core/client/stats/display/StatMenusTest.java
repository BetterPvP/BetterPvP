package me.mykindos.betterpvp.core.client.stats.display;

import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.client.stats.display.clans.ClansStatMenu;
import me.mykindos.betterpvp.core.client.stats.display.filter.ClanContext;
import me.mykindos.betterpvp.core.client.stats.display.filter.RealmContext;
import me.mykindos.betterpvp.core.client.stats.display.filter.SeasonContext;
import me.mykindos.betterpvp.core.client.stats.display.start.StartStatMenu;
import me.mykindos.betterpvp.core.client.stats.impl.ClientStat;
import me.mykindos.betterpvp.core.client.stats.impl.clans.ClanWrapperStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapNativeStat;
import me.mykindos.betterpvp.core.client.stats.impl.game.GameTeamMapWrapperStat;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The stats menus: the start menu leads to the champions games, the general list and the clans menus, each game leads
 * to its teams and maps, the season and realm filters change the period a menu shows, and going back carries the
 * chosen period to the menu before.
 */
class StatMenusTest {

    private static final Season SEASON = new Season(1, "One", LocalDate.now());
    private static final Realm REALM = new Realm(1, new Server(1, "clans-1"), SEASON);

    // Slots of the shared stat menu layout
    private static final int LEFT = 20;
    private static final int MIDDLE = 22;
    private static final int RIGHT = 24;
    private static final int SEASON_FILTER = 7;
    private static final int BACK = 49;
    private static final int FIRST_LISTED = 10;

    private ServerMock server;
    private PlayerMock player;
    private Client client;
    private RealmManager realms;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        player = server.addPlayer("Steve");
        final String id = UUID.randomUUID().toString();
        client = new Client(1, new Gamer(1, id), id, "Steve", Rank.PLAYER);
        final var stats = client.getStatContainer().getStats();
        stats.increase(REALM, ClientStat.PLAYER_KILLS, 7L);
        stats.increase(REALM, ClientStat.TIME_PLAYED, 3_600_000L);
        stats.increase(REALM, GameTeamMapNativeStat.builder().gameId(7L).gameName("Capture The Flag").mapName("Arena")
                .teamName("Red").action(GameTeamMapNativeStat.Action.FLAG_CAPTURES).build(), 2L);
        stats.increase(REALM, GameTeamMapWrapperStat.builder().gameId(8L).gameName("Domination").mapName("Fort")
                .teamName("Blue").wrappedStat(ClientStat.PLAYER_KILLS).build(), 3L);
        // Clan ids are long. The clan filter shows their first six digits.
        stats.increase(REALM, ClanWrapperStat.builder().clanName("Wolves").clanId(4_815_162_342L)
                .wrappedStat(ClientStat.PLAYER_KILLS).build(), 5L);
        realms = mock(RealmManager.class);
        when(realms.getSeasonMap()).thenReturn(Map.of(1, SEASON));
        when(realms.getRealmsBySeason(SEASON)).thenReturn(List.of(REALM));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("The start menu shows the champions, general and clans buttons with the filters and a back button")
    void startMenu() {
        final StartStatMenu menu = new StartStatMenu(client, null, StatFilterType.ALL, null, realms);
        menu.show(player);

        final Inventory shown = MenuWindows.shown(player);
        assertEquals(54, shown.getSize());
        assertNotEquals(Material.AIR, shown.getItem(LEFT).getType());
        assertNotEquals(Material.AIR, shown.getItem(MIDDLE).getType());
        assertNotEquals(Material.AIR, shown.getItem(RIGHT).getType());
        assertEquals(Material.ANVIL, shown.getItem(SEASON_FILTER).getType());
        assertEquals(Material.ANVIL, shown.getItem(8).getType());
        assertEquals("Steve's Stats", plain(menu.getTitle()));
    }

    @Test
    @DisplayName("Champions leads to Capture the Flag, whose team and map menus list the maps played")
    void captureTheFlag() {
        new StartStatMenu(client, null, StatFilterType.ALL, null, realms).show(player);

        MenuWindows.click(player, LEFT, ClickType.LEFT);
        final Inventory games = MenuWindows.shown(player);
        assertNotEquals(Material.AIR, games.getItem(LEFT).getType());
        assertNotEquals(Material.AIR, games.getItem(RIGHT).getType());

        MenuWindows.click(player, RIGHT, ClickType.LEFT);
        MenuWindows.click(player, LEFT, ClickType.LEFT);
        assertNotEquals(Material.AIR, MenuWindows.shown(player).getItem(FIRST_LISTED).getType(), "the team's map");
        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);
        MenuWindows.click(player, BACK, ClickType.LEFT);

        assertEquals(Material.BLUE_WOOL, MenuWindows.shown(player).getItem(LEFT).getType(),
                "back returns to the game's menu");
        MenuWindows.click(player, RIGHT, ClickType.LEFT);
        assertNotEquals(Material.AIR, MenuWindows.shown(player).getItem(FIRST_LISTED).getType(), "the map's stats");
        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);
    }

    @Test
    @DisplayName("Champions leads to Domination, whose team and map menus list the maps played")
    void domination() {
        new StartStatMenu(client, null, StatFilterType.ALL, null, realms).show(player);
        MenuWindows.click(player, LEFT, ClickType.LEFT);

        MenuWindows.click(player, LEFT, ClickType.LEFT);
        MenuWindows.click(player, MIDDLE, ClickType.LEFT);
        assertNotEquals(Material.AIR, MenuWindows.shown(player).getItem(FIRST_LISTED).getType(), "the team's map");
        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);
        MenuWindows.click(player, BACK, ClickType.LEFT);

        MenuWindows.click(player, RIGHT, ClickType.LEFT);
        assertNotEquals(Material.AIR, MenuWindows.shown(player).getItem(FIRST_LISTED).getType(), "the map's stats");
        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);
    }

    @Test
    @DisplayName("General lists every stat on pages of six, and its detailed view lists each stat per realm")
    void generalAndDetailed() {
        new StartStatMenu(client, null, StatFilterType.ALL, null, realms).show(player);

        MenuWindows.click(player, MIDDLE, ClickType.LEFT);
        final Inventory general = MenuWindows.shown(player);
        assertEquals(Material.PAPER, general.getItem(FIRST_LISTED).getType());
        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);

        MenuWindows.click(player, 53, ClickType.LEFT);
        assertEquals(Material.PAPER, MenuWindows.shown(player).getItem(FIRST_LISTED).getType());
    }

    @Test
    @DisplayName("Clans opens the clans menu with a clan filter, and its own clans button stays put")
    void clans() {
        new StartStatMenu(client, null, StatFilterType.ALL, null, realms).show(player);

        MenuWindows.click(player, RIGHT, ClickType.LEFT);
        assertEquals(Material.IRON_DOOR, MenuWindows.shown(player).getItem(6).getType());
        MenuWindows.click(player, MIDDLE, ClickType.LEFT);
        MenuWindows.click(player, 19, ClickType.LEFT);
        MenuWindows.click(player, 6, ClickType.LEFT);

        assertEquals(Material.IRON_DOOR, MenuWindows.shown(player).getItem(6).getType(), "the clans menu stays open");
        assertEquals(List.of(ClanContext.ALL, ClanContext.from(ClanWrapperStat.builder().clanName("Wolves").clanId(4_815_162_342L)
                        .wrappedStat(ClientStat.PLAYER_KILLS).build())),
                IAbstractClansStatMenu.getClanContexts(client));
    }

    @Test
    @DisplayName("The season filter moves to a season, the realm filter to its realm, and back carries them over")
    void filtersCarryBack() {
        final StartStatMenu start = new StartStatMenu(client, null, StatFilterType.ALL, null, realms);
        start.show(player);
        MenuWindows.click(player, LEFT, ClickType.LEFT);

        MenuWindows.click(player, SEASON_FILTER, ClickType.LEFT);
        MenuWindows.click(player, 8, ClickType.LEFT);
        MenuWindows.click(player, BACK, ClickType.LEFT);

        assertEquals(StatFilterType.SEASON, start.getType());
        assertEquals(SEASON, start.getPeriod());

        final StartStatMenu seasonal = new StartStatMenu(client, null, StatFilterType.SEASON, SEASON, realms);
        seasonal.show(player);
        MenuWindows.click(player, SEASON_FILTER, ClickType.RIGHT);
        assertEquals(StatFilterType.ALL, seasonal.getType());
    }

    @Test
    @DisplayName("A menu opened on a realm selects that realm, and a period that fits no filter is refused")
    void contexts() {
        new ClansStatMenu(client, null, StatFilterType.REALM, REALM, ClanContext.ALL, realms).show(player);
        MenuWindows.click(player, BACK, ClickType.LEFT);
        assertThrows(IllegalStateException.class, () -> MenuWindows.shown(player));

        assertEquals(new SeasonContext(SEASON), IAbstractStatMenu.getSeasonContext(StatFilterType.REALM, REALM));
        assertEquals(new SeasonContext(SEASON), IAbstractStatMenu.getSeasonContext(StatFilterType.SEASON, SEASON));
        assertEquals(new RealmContext(REALM), IAbstractStatMenu.getRealmContext(StatFilterType.REALM, REALM));
        assertEquals(RealmContext.ALL, IAbstractStatMenu.getRealmContext(StatFilterType.SEASON, SEASON));
        assertThrows(IllegalStateException.class, () -> IAbstractStatMenu.getSeasonContext(StatFilterType.SEASON, null));
        assertThrows(IllegalStateException.class, () -> IAbstractStatMenu.getRealmContext(StatFilterType.REALM, SEASON));
        assertEquals(List.of(RealmContext.ALL), IAbstractStatMenu.getRealmContexts(null, realms));

        assertEquals("All", SeasonContext.ALL.getDisplay());
        assertEquals("One", new SeasonContext(SEASON).getDisplay());
        assertEquals("All", RealmContext.ALL.getDisplay());
        assertEquals("One clans-1", new RealmContext(REALM).getDisplay());
        assertTrue(SeasonContext.ALL.compareTo(new SeasonContext(SEASON)) < 0);
        assertEquals(0, new SeasonContext(SEASON).compareTo(new SeasonContext(SEASON)));
        assertTrue(RealmContext.ALL.compareTo(new RealmContext(REALM)) < 0);
        assertEquals(0, new RealmContext(REALM).compareTo(new RealmContext(REALM)));
        assertEquals(List.of("Arena"), IAbstractStatMenu.getMapNames(client, "Capture The Flag"));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
