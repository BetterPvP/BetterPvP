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
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDManager;
import me.mykindos.betterpvp.core.item.component.impl.uuid.UUIDProperty;
import me.mykindos.betterpvp.core.item.service.ComponentLookupService;
import me.mykindos.betterpvp.core.logging.repository.LogRepository;
import me.mykindos.betterpvp.core.utilities.search.SearchEngineBase;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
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
        final CustomGiveCommand command = new CustomGiveCommand(factory, registry, clientManager);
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
        final CustomGiveCommand command = new CustomGiveCommand(factory, registry, clientManager);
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
        final CustomGiveCommand command = new CustomGiveCommand(factory, registry, clientManager);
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
    @DisplayName("Searching shows usage, rejects a bad or unknown item id, and asks who holds tracked items")
    void search() {
        final UUIDManager uuids = mock(UUIDManager.class);
        final UUIDController controller = mock(UUIDController.class);
        final LogRepository logs = mock(LogRepository.class);
        final SearchCommand.SearchItemSubCommand item = new SearchCommand.SearchItemSubCommand(uuids, logs);
        final SearchCommand.SearchPlayerSubCommand byPlayer = new SearchCommand.SearchPlayerSubCommand(mock(Core.class), clientManager, logs);
        final SearchCommand.SearchOnlineSubCommand online = new SearchCommand.SearchOnlineSubCommand(clientManager, controller);
        final SearchCommand command = new SearchCommand(item, byPlayer, online);
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        final UUID unknown = UUID.randomUUID();
        when(uuids.getObject(unknown.toString())).thenReturn(Optional.empty());

        command.execute(mod, client(mod));
        item.execute(mod, client(mod));
        item.execute(mod, client(mod), "not-a-uuid");
        item.execute(mod, client(mod), unknown.toString());
        byPlayer.execute(mod, client(mod));
        assertEquals(List.of("core.command.search.usage", "core.command.search.item.usage",
                "core.command.search.item.invalid_uuid", "core.command.search.item.not_found",
                "core.command.search.player.usage"), keys(mod));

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
    @DisplayName("Search completion offers tracked item ids containing what was typed")
    void searchCompletion() {
        final UUIDManager uuids = mock(UUIDManager.class);
        final SearchCommand.SearchItemSubCommand item = new SearchCommand.SearchItemSubCommand(uuids, mock(LogRepository.class));
        final PlayerMock mod = join("Moderator", Rank.MODERATOR);
        final Map<String, UUIDItem> tracked = new HashMap<>();
        tracked.put("abc-123", null);
        tracked.put("def-456", null);
        when(uuids.getObjects()).thenReturn(tracked);

        assertEquals(List.of("abc-123"), item.processTabComplete(mod, new String[]{"ABC"}));
        assertEquals("ITEMUUID", item.getArgumentType(1));
        assertEquals("NONE", item.getArgumentType(2));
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
        final InvSeeCommand command = new InvSeeCommand(mock(Core.class), clientManager, registry, mock(ComponentLookupService.class));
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
