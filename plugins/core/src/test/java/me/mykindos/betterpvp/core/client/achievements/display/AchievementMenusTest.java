package me.mykindos.betterpvp.core.client.achievements.display;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.achievements.IAchievement;
import me.mykindos.betterpvp.core.client.achievements.category.AchievementCategoryManager;
import me.mykindos.betterpvp.core.client.achievements.category.IAchievementCategory;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementCompletion;
import me.mykindos.betterpvp.core.client.achievements.repository.AchievementManager;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.profile.menu.ProfileMenu;
import me.mykindos.betterpvp.core.client.stats.RealmManager;
import me.mykindos.betterpvp.core.client.stats.StatFilterType;
import me.mykindos.betterpvp.core.framework.feature.MenuWindows;
import me.mykindos.betterpvp.core.server.Realm;
import me.mykindos.betterpvp.core.server.Season;
import me.mykindos.betterpvp.core.server.Server;
import me.mykindos.betterpvp.core.utilities.model.description.Description;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The profile and achievement menus: the profile leads to stats and to the global or seasonal achievements and shows
 * the latest unlocks, a category opens its sub-categories and achievements, categories with no achievement of the
 * chosen scope are left out, and achievements are listed closest to done first.
 */
class AchievementMenusTest {

    private static final Season SEASON = new Season(1, "One", LocalDate.now());
    private static final Realm REALM = new Realm(1, new Server(1, "clans-1"), SEASON);

    private static final int FIRST_LISTED = 10;

    private final Map<String, IAchievementCategory> categories = new HashMap<>();
    private final Map<NamespacedKey, IAchievement> achievements = new HashMap<>();

    private ServerMock server;
    private PlayerMock player;
    private Client client;
    private AchievementManager manager;
    private RealmManager realms;
    private Realm previousRealm;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        MenuWindows.open();
        previousRealm = Core.getCurrentRealm();
        Core.setCurrentRealm(REALM);
        player = server.addPlayer("Steve");
        final String id = UUID.randomUUID().toString();
        client = new Client(1, new Gamer(1, id), id, "Steve", Rank.PLAYER);

        final IAchievementCategory combat = category("combat", Material.IRON_SWORD);
        final IAchievementCategory kills = category("kills", Material.SKELETON_SKULL);
        when(kills.getParent()).thenReturn(key("combat"));
        combat.addChild(kills);
        final IAchievementCategory empty = category("empty", Material.BARRIER);
        achievement("first_blood", kills, StatFilterType.ALL, Material.REDSTONE, 0.5f);
        achievement("explorer", null, StatFilterType.ALL, Material.COMPASS, 0.9f);
        achievement("veteran", null, StatFilterType.ALL, Material.SHIELD, 0.1f);
        achievement("season_kills", null, StatFilterType.SEASON, Material.CLOCK, 0.3f);

        final AchievementCategoryManager categoryManager = mock(AchievementCategoryManager.class);
        when(categoryManager.getObjects()).thenReturn(categories);
        manager = mock(AchievementManager.class);
        when(manager.getAchievementCategoryManager()).thenReturn(categoryManager);
        when(manager.getObjects()).thenReturn(achievements);
        when(manager.getObject(any(NamespacedKey.class)))
                .thenAnswer(call -> Optional.ofNullable(achievements.get(call.<NamespacedKey>getArgument(0))));
        realms = mock(RealmManager.class);
        when(realms.getSeasonMap()).thenReturn(Map.of(1, SEASON));
        when(realms.getRealmsBySeason(SEASON)).thenReturn(List.of(REALM));
        assertNull(empty.getParent());
    }

    @AfterEach
    void tearDown() {
        Core.setCurrentRealm(previousRealm);
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Global achievements list the top categories with achievements, then those closest to done")
    void globalAchievements() {
        final AchievementMenu menu = new AchievementMenu(client, manager, realms);
        menu.show(player);

        final Inventory shown = MenuWindows.shown(player);
        assertEquals(Material.IRON_SWORD, shown.getItem(FIRST_LISTED).getType(), "combat, which holds kills");
        assertEquals(Material.COMPASS, shown.getItem(11).getType(), "the most complete achievement");
        assertEquals(Material.SHIELD, shown.getItem(12).getType());
        assertEquals(Material.AIR, shown.getItem(13) == null ? Material.AIR : shown.getItem(13).getType(),
                "the empty category is left out");
        assertEquals("Achievements - Global", plain(menu.getTitle()));
    }

    @Test
    @DisplayName("A category opens its sub-categories, a sub-category its achievements, and back returns")
    void categoriesNest() {
        new AchievementMenu(client, manager, realms).show(player);

        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);
        assertEquals(Material.SKELETON_SKULL, MenuWindows.shown(player).getItem(FIRST_LISTED).getType());
        MenuWindows.click(player, FIRST_LISTED, ClickType.LEFT);
        assertEquals(Material.REDSTONE, MenuWindows.shown(player).getItem(FIRST_LISTED).getType());

        MenuWindows.click(player, 49, ClickType.LEFT);
        assertEquals(Material.SKELETON_SKULL, MenuWindows.shown(player).getItem(FIRST_LISTED).getType());
    }

    @Test
    @DisplayName("Seasonal achievements list only seasonal ones, with a season filter that has no all option")
    void seasonalAchievements() {
        final AchievementMenu menu = new AchievementMenu(client, null, StatFilterType.SEASON, SEASON, manager, realms,
                null);
        menu.show(player);

        final Inventory shown = MenuWindows.shown(player);
        assertEquals(Material.CLOCK, shown.getItem(FIRST_LISTED).getType());
        assertEquals(Material.ANVIL, shown.getItem(7).getType());
        assertEquals(List.of(SEASON), menu.getSeasonFilterButton().getContexts().stream()
                .map(context -> context.getSeason()).toList());
        assertEquals("Achievements - Seasonal", plain(menu.getTitle()));

        MenuWindows.click(player, 7, ClickType.LEFT);
        assertEquals(Material.CLOCK, MenuWindows.shown(player).getItem(FIRST_LISTED).getType());
    }

    @Test
    @DisplayName("The profile shows stats, achievements and the latest unlocks, newest first")
    void profile() {
        final NamespacedKey veteran = key("veteran");
        final NamespacedKey explorer = key("explorer");
        client.getStatContainer().getAchievementCompletions().addCompletion(new AchievementCompletion(1, client,
                veteran, StatFilterType.ALL, null, LocalDateTime.now().minusDays(2)));
        client.getStatContainer().getAchievementCompletions().addCompletion(new AchievementCompletion(2, client,
                explorer, StatFilterType.ALL, null, LocalDateTime.now().minusMinutes(5)));
        client.getStatContainer().getAchievementCompletions().addCompletion(new AchievementCompletion(3, client,
                key("retired"), StatFilterType.ALL, null, LocalDateTime.now().minusDays(9)));

        final ProfileMenu menu = new ProfileMenu(client, manager, realms);
        menu.show(player);

        final Inventory shown = MenuWindows.shown(player);
        assertEquals(36, shown.getSize());
        assertEquals(Material.BOOK, shown.getItem(12).getType());
        assertEquals(Material.NETHER_STAR, shown.getItem(14).getType());
        assertEquals(Material.COMPASS, shown.getItem(29).getType(), "the newest unlock comes first");
        assertEquals(Material.SHIELD, shown.getItem(30).getType());
        assertEquals("core.menu.profile.title", ((TranslatableComponent) menu.getTitle()).key());

        MenuWindows.click(player, 12, ClickType.LEFT);
        assertEquals(54, MenuWindows.shown(player).getSize(), "the stats menu");
    }

    @Test
    @DisplayName("The scope menu opens global or this season's achievements, and back returns to the profile")
    void scopeMenu() {
        final ProfileMenu profile = new ProfileMenu(client, manager, realms);
        profile.show(player);
        MenuWindows.click(player, 14, ClickType.LEFT);
        final AchievementScopeMenu scope = new AchievementScopeMenu(client, manager, realms, profile);
        assertEquals("core.menu.achievement.scope.title", ((TranslatableComponent) scope.getTitle()).key());
        assertEquals(Material.NETHER_STAR, MenuWindows.shown(player).getItem(11).getType());
        assertEquals(Material.CLOCK, MenuWindows.shown(player).getItem(15).getType());

        MenuWindows.click(player, 11, ClickType.LEFT);
        assertEquals(Material.COMPASS, MenuWindows.shown(player).getItem(11).getType());
        MenuWindows.click(player, 49, ClickType.LEFT);

        MenuWindows.click(player, 15, ClickType.LEFT);
        assertEquals(Material.CLOCK, MenuWindows.shown(player).getItem(FIRST_LISTED).getType());
        MenuWindows.click(player, 49, ClickType.LEFT);
        MenuWindows.click(player, 22, ClickType.LEFT);

        assertEquals(36, MenuWindows.shown(player).getSize(), "back on the profile");
    }

    // A mock rather than a subclass, so the achievements module's scan for categories doesn't find it
    private IAchievementCategory category(String name, Material icon) {
        final IAchievementCategory category = mock(IAchievementCategory.class);
        final List<IAchievementCategory> children = new ArrayList<>();
        when(category.getNamespacedKey()).thenReturn(key(name));
        when(category.getChildren()).thenReturn(children);
        doAnswer(call -> children.add(call.getArgument(0))).when(category).addChild(any());
        final ItemView view = ItemView.builder().material(icon).displayName(Component.text(name)).build();
        when(category.getItemView(any(), any(), any())).thenReturn(view);
        categories.put(key(name).asString(), category);
        return category;
    }

    private void achievement(String name, IAchievementCategory category, StatFilterType type, Material icon,
                             float complete) {
        final IAchievement achievement = mock(IAchievement.class);
        when(achievement.getName()).thenReturn(name);
        when(achievement.getNamespacedKey()).thenReturn(key(name));
        final NamespacedKey categoryKey = category == null ? null : category.getNamespacedKey();
        when(achievement.getAchievementCategory()).thenReturn(categoryKey);
        when(achievement.getAchievementFilterType()).thenReturn(type);
        when(achievement.getPriority(any(), any(), any())).thenReturn((int) (1_000_000 - complete * 1_000_000));
        when(achievement.getMaterial(any(), any(), any())).thenReturn(icon);
        when(achievement.getDescription(any(), any(), any())).thenReturn(Description.builder()
                .icon(ItemView.builder().material(icon).displayName(Component.text(name)).build()).build());
        achievements.put(key(name), achievement);
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey("test", name);
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }
}
