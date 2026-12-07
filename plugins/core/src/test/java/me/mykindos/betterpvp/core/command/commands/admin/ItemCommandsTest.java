package me.mykindos.betterpvp.core.command.commands.admin;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.Client;
import me.mykindos.betterpvp.core.client.Rank;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRarity;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDController;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDItem;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import me.mykindos.betterpvp.core.logging.LogContext;
import me.mykindos.betterpvp.core.logging.menu.CachedLogMenu;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.logging.item.ItemEventRepository;
import me.mykindos.betterpvp.core.logging.item.ItemTrail;
import me.mykindos.betterpvp.core.logging.item.RecordedItemTrail;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Staff commands about items: giving custom items, finding who holds tracked items, reading an item's data, and the
 * checks in front of opening someone's inventory.
 */
class ItemCommandsTest {

    private static final NamespacedKey SWORD_KEY = new NamespacedKey("core", "sword");

    private ServerMock server;
    private MockedStatic<JavaPlugin> plugins;
    private final Map<UUID, Client> clients = new HashMap<>();
    private final ClientManager clientManager = mock(ClientManager.class);
    private final ItemFactory factory = mock(ItemFactory.class);
    private final ItemRegistry registry = mock(ItemRegistry.class);

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugins = Mockito.mockStatic(JavaPlugin.class, Mockito.CALLS_REAL_METHODS);
        plugins.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(mock(Core.class));
        when(clientManager.search()).thenAnswer(call -> new SearchEngineBase<>(this::stored, this::stored,
                name -> clients.values().stream().filter(c -> c.getName().equalsIgnoreCase(name)).findFirst()));
    }

    @AfterEach
    void tearDown() {
        plugins.close();
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("Give needs a player and an item, checks the amount, and tells staff once the stacks are handed over")
    void give() {
        final CustomGiveCommand command = new CustomGiveCommand(factory, registry, clientManager, new RecordedItemTrail(registry).trail());
        final PlayerMock admin = join("Admin", Rank.ADMIN);
        final PlayerMock target = join("Alex", Rank.PLAYER);
        sword(ItemRarity.COMMON);

        command.execute(admin, client(admin), "Alex");
        command.execute(admin, client(admin), "Nobody", "sword");
        command.execute(admin, client(admin), "Alex", "missing");
        command.execute(admin, client(admin), "Alex", "core:sword", "0");
        command.execute(admin, client(admin), "Alex", "core:sword", "lots");
        assertEquals(List.of("core.command.give.usage", "core.command.give.invalid_player",
                "core.command.give.invalid_item", "core.command.give.amount_positive",
                "core.command.give.invalid_number"), keys(admin));

        command.execute(admin, client(admin), "Alex", "core:sword", "70");

        int given = 0;
        for (ItemStack stack : target.getInventory().getContents()) {
            if (stack != null && stack.getType() == Material.STONE) {
                given += stack.getAmount();
            }
        }
        assertEquals(70, given, "split into stacks of the item's size");
        final ArgumentCaptor<Component> told = ArgumentCaptor.forClass(Component.class);
        verify(clientManager).sendMessageToRank(eq("core.prefix.core"), told.capture(), eq(Rank.HELPER));
        assertEquals("core.command.give.success", ((TranslatableComponent) told.getValue()).key());
    }

    @Test
    @DisplayName("A short item name gives the one item it matches, says when it matches several, and important items are logged")
    void giveByShortName() {
        final CustomGiveCommand command = new CustomGiveCommand(factory, registry, clientManager, new RecordedItemTrail(registry).trail());
        final PlayerMock admin = join("Admin", Rank.ADMIN);
        final PlayerMock target = join("Alex", Rank.PLAYER);
        final BaseItem sword = sword(ItemRarity.LEGENDARY);
        when(registry.getItemsByKey("sword")).thenReturn(Map.of(SWORD_KEY, sword));
        final Map<NamespacedKey, BaseItem> two = new LinkedHashMap<>();
        two.put(SWORD_KEY, sword);
        two.put(new NamespacedKey("clans", "sword"), mock(BaseItem.class));
        when(registry.getItemsByKey("blade")).thenReturn(two);

        command.execute(admin, client(admin), "Alex", "blade");
        assertEquals(List.of("core.command.give.too_many_matches"), keys(admin));

        command.execute(admin, client(admin), "Alex", "sword");
        assertTrue(target.getInventory().contains(Material.STONE));
        verify(clientManager).sendMessageToRank(eq("core.prefix.core"), any(Component.class), eq(Rank.HELPER));
    }

    @Test
    @DisplayName("Completing give offers players, then item keys containing what was typed")
    void giveCompletion() {
        final CustomGiveCommand command = new CustomGiveCommand(factory, registry, clientManager, new RecordedItemTrail(registry).trail());
        final PlayerMock admin = join("Admin", Rank.ADMIN);
        final Map<NamespacedKey, BaseItem> sorted = new LinkedHashMap<>();
        sorted.put(SWORD_KEY, mock(BaseItem.class));
        sorted.put(new NamespacedKey("core", "shield"), mock(BaseItem.class));
        when(registry.getItemsSorted()).thenReturn(sorted);

        assertEquals(List.of("core:sword"), command.processTabComplete(admin, new String[]{"Admin", "SWO"}));
        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("CUSTOMITEM", command.getArgumentType(2));
        assertEquals("NONE", command.getArgumentType(3));
        assertEquals("give", command.getName());
    }

    @Test
    @DisplayName("Searching shows usage, rejects a short or impossible id, says when nothing matches, and asks who holds tracked items")
    void search() {
        final UUIDController controller = mock(UUIDController.class);
        final LogRepository logs = inlineLogs();
        final ItemEventRepository events = mock(ItemEventRepository.class);
        final SearchCommand.SearchItemSubCommand item = new SearchCommand.SearchItemSubCommand(events, logs);
        final SearchCommand.SearchPlayerSubCommand byPlayer = new SearchCommand.SearchPlayerSubCommand(mock(Core.class), clientManager, logs);
        final SearchCommand.SearchOnlineSubCommand online = new SearchCommand.SearchOnlineSubCommand(clientManager, controller);
        final SearchCommand command = new SearchCommand(item, byPlayer, online);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        when(events.findItems(anyString(), anyInt())).thenReturn(List.of());

        command.execute(mod, client(mod));
        item.execute(mod, client(mod));
        item.execute(mod, client(mod), "abc");
        item.execute(mod, client(mod), "not-an-id");
        item.execute(mod, client(mod), "abcd");
        byPlayer.execute(mod, client(mod));
        assertEquals(List.of("core.command.search.usage", "core.command.search.item.usage",
                "core.command.search.item.too_short", "core.command.search.item.invalid_id",
                "core.command.search.item.not_found", "core.command.search.player.usage"), keys(mod));
        verify(events).findItems("abcd", SearchCommand.SearchItemSubCommand.MAX_MATCHES + 1);

        byPlayer.execute(mod, client(mod), "Nobody");
        eventually(() -> assertEquals(List.of("core.command.search.player.invalid_player"), keys(mod)));

        online.execute(mod, client(mod));
        assertEquals(List.of("core.command.search.online.none"), keys(mod));
        verify(clientManager).sendMessageToRank(eq("core.prefix.search"), any(Component.class), eq(Rank.TRIAL_MOD));

        final PlayerMock holder = join("Holder", Rank.PLAYER);
        when(controller.getUUIDItems(holder)).thenReturn(List.of(new UUIDController.UUIDEntry(
                new UUIDItem(UUID.randomUUID(), "core", "sword"), mock(ItemInstance.class))));
        online.execute(mod, client(mod));
        assertEquals(List.of("core.command.search.online.holding"), keys(mod));
    }

    @Test
    @DisplayName("An id that matches one item in the trail opens its history, titled with its name, and a full id does too")
    void searchOneMatch() {
        final LogRepository logs = inlineLogs();
        final ItemEventRepository events = mock(ItemEventRepository.class);
        final SearchCommand.SearchItemSubCommand item = new SearchCommand.SearchItemSubCommand(events, logs);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        final String id = UUID.randomUUID().toString();
        final ItemEventRepository.ItemMatch match = new ItemEventRepository.ItemMatch(id, "champions:giants_broadsword");
        when(events.findItems(anyString(), anyInt())).thenReturn(List.of(match));
        when(logs.getLogsWithContextAndAction(anyString(), anyString(), any())).thenReturn(new ArrayList<>());

        for (String typed : List.of(id.substring(0, 8).toUpperCase(), id)) {
            final List<CachedLogMenu> opened = new ArrayList<>();
            try (MockedConstruction<CachedLogMenu> menus = Mockito.mockConstruction(CachedLogMenu.class,
                    (menu, context) -> {
                        assertEquals(List.of("champions:giants_broadsword", LogContext.ITEM, id, "ITEM_"),
                                context.arguments().subList(0, 4));
                        opened.add(menu);
                    })) {
                item.execute(mod, client(mod), typed);
                assertEquals(1, opened.size(), "one history opens for " + typed);
                verify(opened.getFirst()).show(mod);
            }
            verify(events).findItems(typed, SearchCommand.SearchItemSubCommand.MAX_MATCHES + 1);
        }
        assertEquals(List.of(), keys(mod));
    }

    @Test
    @DisplayName("An id that matches several items lists them to click, and says when there are more than it shows")
    void searchSeveralMatches() {
        final LogRepository logs = inlineLogs();
        final ItemEventRepository events = mock(ItemEventRepository.class);
        final SearchCommand.SearchItemSubCommand item = new SearchCommand.SearchItemSubCommand(events, logs);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        final List<ItemEventRepository.ItemMatch> eleven = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            eleven.add(new ItemEventRepository.ItemMatch("abcd-" + i, i == 0 ? null : "core:item_" + i));
        }
        when(events.findItems("abcd", 11)).thenReturn(eleven.subList(0, 3), eleven);

        item.execute(mod, client(mod), "abcd");
        Component listed = mod.nextComponentMessage();
        assertEquals("core.command.search.item.several", key(listed));
        assertEquals(List.of("/search item abcd-0", "/search item abcd-1", "/search item abcd-2"), clicks(listed));

        item.execute(mod, client(mod), "abcd");
        listed = mod.nextComponentMessage();
        assertEquals("core.command.search.item.too_many", key(listed));
        assertEquals(SearchCommand.SearchItemSubCommand.MAX_MATCHES, clicks(listed).size());
        assertEquals("/search item abcd-9", clicks(listed).getLast());
    }

    @Test
    @DisplayName("The item id is not completed, since that would read the trail on every key")
    void searchCompletion() {
        final LogRepository logs = inlineLogs();
        final ItemEventRepository events = mock(ItemEventRepository.class);
        final SearchCommand.SearchItemSubCommand item = new SearchCommand.SearchItemSubCommand(events, logs);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);

        assertEquals(List.of(), item.processTabComplete(mod, new String[]{"ABC"}));
        assertEquals("NONE", item.getArgumentType(1));
        Mockito.verifyNoInteractions(events, logs);
        assertEquals("PLAYER", new SearchCommand.SearchPlayerSubCommand(mock(Core.class), clientManager, null).getArgumentType(1));
    }

    @Test
    @DisplayName("Item info names the held type, and an empty hand has no data to show")
    void itemInfo() {
        final ItemInfoCommand command = new ItemInfoCommand();
        final PlayerMock admin = join("Admin", Rank.ADMIN);

        command.execute(admin, client(admin));

        // The data of a real item is read through the server's own container class, which MockBukkit has none of
        assertEquals(List.of("core.command.iteminfo.type", "core.command.iteminfo.no_meta"), keys(admin));
        assertEquals(Rank.ADMIN, command.getRequiredRank());
        assertEquals("NONE", command.getArgumentType(1));
    }

    @Test
    @DisplayName("Viewing an inventory needs a name, and an unknown player is reported")
    void invSee() {
        final InvSeeCommand command = new InvSeeCommand(mock(Core.class), clientManager, registry, mock(ItemTrail.class), mock(ComponentLookupService.class));
        final PlayerMock admin = join("Admin", Rank.ADMIN);

        command.execute(admin, client(admin));
        assertEquals(List.of("core.command.invsee.usage"), keys(admin));

        command.execute(admin, client(admin), "Nobody");
        eventually(() -> assertEquals(List.of("core.command.invsee.target_not_found"), keys(admin)));
        assertEquals("PLAYER", command.getArgumentType(1));
        assertEquals("NONE", command.getArgumentType(2));
        assertTrue(command.getAliases().contains("openinv"));
    }

    private BaseItem sword(ItemRarity rarity) {
        final BaseItem sword = mock(BaseItem.class);
        when(registry.getItem(anyString())).thenAnswer(call -> "core:sword".equals(call.getArgument(0)) ? sword : null);
        when(registry.getItemsByKey("missing")).thenReturn(Map.of());
        when(registry.getKey(sword)).thenReturn(SWORD_KEY);
        when(factory.create(sword)).thenAnswer(call -> {
            final ItemInstance instance = mock(ItemInstance.class);
            when(instance.createItemStack()).thenReturn(new ItemStack(Material.STONE));
            when(instance.getRarity()).thenReturn(rarity);
            when(instance.getComponent(UUIDProperty.class)).thenReturn(Optional.empty());
            return instance;
        });
        return sword;
    }

    /** A log repository whose off-thread and main-thread hops run at once, so a search answers before it returns. */
    private static LogRepository inlineLogs() {
        final LogRepository logs = mock(LogRepository.class);
        Mockito.doAnswer(call -> {
            call.<Runnable>getArgument(0).run();
            return null;
        }).when(logs).runAsync(any());
        Mockito.doAnswer(call -> {
            call.<Runnable>getArgument(0).run();
            return null;
        }).when(logs).runSync(any());
        return logs;
    }

    /** Some replies are sent off the main thread, so they are waited for, up to five seconds. */
    private static void eventually(Runnable assertion) {
        final long deadline = System.currentTimeMillis() + 5_000;
        while (true) {
            try {
                assertion.run();
                return;
            } catch (AssertionError | RuntimeException e) {
                if (System.currentTimeMillis() > deadline) {
                    throw e;
                }
                Thread.onSpinWait();
            }
        }
    }

    private Optional<Client> stored(UUID id) {
        return Optional.ofNullable(clients.get(id));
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

    private static List<String> keys(PlayerMock player) {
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

    /** The commands the lines of a message run when clicked, in order. */
    private static List<String> clicks(Component component) {
        final List<String> clicks = new ArrayList<>();
        if (component.clickEvent() != null && component.clickEvent().action() == ClickEvent.Action.RUN_COMMAND) {
            clicks.add(((ClickEvent.Payload.Text) component.clickEvent().payload()).value());
        }
        for (Component child : component.children()) {
            clicks.addAll(clicks(child));
        }
        return clicks;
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
