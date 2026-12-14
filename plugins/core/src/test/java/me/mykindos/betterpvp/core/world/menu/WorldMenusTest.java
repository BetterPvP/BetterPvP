package me.mykindos.betterpvp.core.world.menu;

import io.papermc.paper.InternalAPIBridge;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.framework.chat.ChatCallbacks;
import me.mykindos.betterpvp.core.framework.feature.MockBukkitGaps;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.world.WorldHandler;
import me.mykindos.betterpvp.core.world.generator.VoidWorldGenerator;
import me.mykindos.betterpvp.core.world.menu.button.FolderButton;
import me.mykindos.betterpvp.core.world.menu.button.WorldButton;
import me.mykindos.betterpvp.core.world.model.BPvPWorld;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The world manager menus, read and clicked without opening a window. */
@DisplayName("The world manager menus")
class WorldMenusTest {

    private static final int[] CONTENT = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};

    @TempDir
    Path folder;

    private final WorldHandler handler = mock(WorldHandler.class);
    private final ChatCallbacks chat = mock(ChatCallbacks.class);
    private ServerMock server;
    private MockedStatic<JavaPlugin> plugin;
    private final Core core = mock(Core.class);
    private PlayerMock admin;

    @BeforeAll
    static void loadMenus() {
        // Drawing an item reads material defaults MockBukkit doesn't have
        MockBukkitGaps.fillDefaultAttributeModifiers();
        // The menu framework builds an empty item stack once, through Paper's bridge, when it first loads
        final InternalAPIBridge api = mock(InternalAPIBridge.class);
        when(api.createEmptyStack()).thenReturn(mock(ItemStack.class));
        try (MockedStatic<InternalAPIBridge> bridge = mockStatic(InternalAPIBridge.class)) {
            bridge.when(InternalAPIBridge::get).thenReturn(api);
            Class.forName(ItemProvider.class.getName(), true, ItemProvider.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        admin = server.addPlayer();
        // A Core that isn't enabled runs the menus' tasks straight away
        plugin = mockStatic(JavaPlugin.class);
        plugin.when(() -> JavaPlugin.getPlugin(Core.class)).thenReturn(core);
    }

    @AfterEach
    void tearDown() {
        plugin.close();
        MockBukkit.unmock();
    }

    @Nested
    @DisplayName("the world manager")
    class Manager {

        @Test
        @DisplayName("shows folders first, sorted, then the worlds outside any folder")
        void rootLevel() {
            worlds("spawn", "camps/camp_1", "arena", "builds/old/fort", "camps/camp_2");

            final GuiWorldManager menu = new GuiWorldManager(core, handler, chat, null);

            assertEquals(List.of("folder builds", "folder camps", "world spawn", "world arena"), contents(menu));
        }

        @Test
        @DisplayName("opening a folder shows what's inside it, and back goes up a level at a time")
        void folders() {
            worlds("spawn", "builds/old/fort", "builds/keep");
            final GuiWorldManager menu = new GuiWorldManager(core, handler, chat, null);

            click(menu, CONTENT[0], ClickType.LEFT);
            assertEquals(List.of("folder old", "world builds/keep"), contents(menu));
            click(menu, CONTENT[0], ClickType.LEFT);
            assertEquals(List.of("world builds/old/fort"), contents(menu));

            menu.handleClick(31, admin, ClickType.LEFT, mock(InventoryClickEvent.class));
            assertEquals(List.of("folder old", "world builds/keep"), contents(menu));
            menu.handleClick(31, admin, ClickType.LEFT, mock(InventoryClickEvent.class));
            assertEquals(List.of("folder builds", "world spawn"), contents(menu));
        }

        @Test
        @DisplayName("creating a world asks for a name in chat, and refuses a bad or taken one")
        void createAsksForAName() {
            worlds("spawn");
            server.addSimpleWorld("taken");
            final GuiWorldManager menu = new GuiWorldManager(core, handler, chat, null);

            click(menu, menu.getSize() - 1, ClickType.LEFT);

            final Consumer<Component> answer = listened();
            answer.accept(Component.text("bad:name:here"));
            answer.accept(Component.text("taken"));
            // Asked for a name, then told the first is bad and the second taken
            assertEquals(3, drain().size());
        }

        @Test
        @DisplayName("loading a world from its button loads it and rebuilds the list")
        void loadsAWorld() {
            final Set<BPvPWorld> worlds = worlds("spawn");
            final BPvPWorld spawn = worlds.iterator().next();
            final GuiWorldManager menu = new GuiWorldManager(core, handler, chat, null);

            click(menu, CONTENT[0], ClickType.RIGHT);

            verify(spawn).createWorld();
            verify(handler, times(2)).getWorlds();
        }
    }

    @Nested
    @DisplayName("a world's button")
    class Button {

        private BPvPWorld world;
        private WorldButton button;

        @BeforeEach
        void button() {
            world = mock(BPvPWorld.class);
            when(world.getName()).thenReturn("arena");
            button = new WorldButton(core, world, chat, handler);
        }

        @Test
        @DisplayName("left click takes the admin to a loaded world's spawn, and does nothing for an unloaded one")
        void teleports() {
            final WorldMock arena = server.addSimpleWorld("arena");
            arena.setSpawnLocation(40, 80, 40);

            button.handleClick(ClickType.LEFT, admin, mock(InventoryClickEvent.class));
            assertFalse(admin.getWorld() == arena);

            when(world.isLoaded()).thenReturn(true);
            when(world.getWorld()).thenReturn(arena);
            button.handleClick(ClickType.LEFT, admin, mock(InventoryClickEvent.class));
            assertEquals(arena, admin.getWorld());
            assertEquals(40, admin.getLocation().getBlockX());
        }

        @Test
        @DisplayName("right click loads an unloaded world and unloads a loaded one")
        void togglesLoaded() {
            button.handleClick(ClickType.RIGHT, admin, mock(InventoryClickEvent.class));
            verify(world).createWorld();

            when(world.isLoaded()).thenReturn(true);
            button.handleClick(ClickType.RIGHT, admin, mock(InventoryClickEvent.class));
            verify(world).unloadWorld();
        }

        @Test
        @DisplayName("shift left click asks for the copy's name, and refuses a bad or taken one")
        void duplicateNeedsAFreeName() {
            server.addSimpleWorld("taken");

            button.handleClick(ClickType.SHIFT_LEFT, admin, mock(InventoryClickEvent.class));
            final Consumer<Component> answer = listened();
            answer.accept(Component.text("bad:name:here"));
            answer.accept(Component.text("taken"));

            verify(world, never()).duplicate(any());
            assertEquals(3, drain().size());
        }

        @Test
        @DisplayName("its item offers teleport only for a loaded world")
        void actions() {
            final String unloaded = clickActions(new WorldButton(core, new BPvPWorld("nowhere"), chat, handler));
            // MockBukkit has no force-loaded chunks, view distance or world folder, which a loaded world describes
            final WorldMock somewhere = spy(server.addSimpleWorld("somewhere"));
            doReturn(List.of()).when(somewhere).getForceLoadedChunks();
            doReturn(10).when(somewhere).getViewDistance();
            doReturn(folder).when(somewhere).getWorldPath();
            final String loaded = clickActions(new WorldButton(core, new BPvPWorld(somewhere), chat, handler));

            assertTrue(loaded.contains("core.menu.world.button.teleport.action"), loaded);
            assertTrue(loaded.contains("core.menu.world.button.unload.action"), loaded);
            assertFalse(unloaded.contains("core.menu.world.button.teleport.action"), unloaded);
            assertTrue(unloaded.contains("core.menu.world.button.load.action"), unloaded);
        }
    }

    @Nested
    @DisplayName("creating a world")
    class Create {

        private GuiCreateWorld menu;

        @BeforeEach
        void menu() {
            menu = new GuiCreateWorld(handler, "fresh", null);
        }

        @Test
        @DisplayName("starts as a normal overworld with no seed set, no structures, not hardcore and not void")
        void defaults() {
            assertEquals("fresh", menu.getCreator().name());
            assertEquals(World.Environment.NORMAL, menu.getCreator().environment());
            assertFalse(menu.getCreator().hardcore());
            assertNull(menu.getCreator().generator());
        }

        @Test
        @DisplayName("before any click, the world type it would create is the one its button shows")
        void theWorldTypeMatchesTheButtonBeforeAnyClick() {
            assertEquals(WorldType.FLAT, menu.getCreator().type());
            assertTrue(plain(menu.getItem(16)).contains("Flat"), plain(menu.getItem(16)));
        }

        @Test
        @DisplayName("the toggles switch void, structures and hardcore on and back off")
        void toggles() {
            click(menu, 12, ClickType.LEFT);
            click(menu, 29, ClickType.LEFT);
            click(menu, 31, ClickType.LEFT);
            assertInstanceOf(VoidWorldGenerator.class, menu.getCreator().generator());
            assertTrue(menu.getCreator().generateStructures());
            assertTrue(menu.getCreator().hardcore());

            click(menu, 12, ClickType.LEFT);
            click(menu, 29, ClickType.LEFT);
            click(menu, 31, ClickType.LEFT);
            assertNull(menu.getCreator().generator());
            assertFalse(menu.getCreator().generateStructures());
            assertFalse(menu.getCreator().hardcore());
        }

        @Test
        @DisplayName("every button shows its setting, and the toggles show the new state after a click")
        void rendersEveryButton() {
            for (int slot : new int[]{10, 12, 14, 16, 29, 31, 44}) {
                assertTrue(menu.getItem(slot).getItemProvider() != null, "slot " + slot + " shows nothing");
            }
            assertTrue(plain(menu.getItem(31)).endsWith("false"));
            click(menu, 31, ClickType.LEFT);
            assertTrue(plain(menu.getItem(31)).endsWith("true"));
            assertTrue(menu.getTitle() != null);
        }

        @Test
        @DisplayName("the dimension and world type cycle forwards with left click and back with right click")
        void cycles() {
            click(menu, 14, ClickType.LEFT);
            assertEquals(World.Environment.NETHER, menu.getCreator().environment());
            click(menu, 14, ClickType.RIGHT);
            click(menu, 14, ClickType.RIGHT);
            assertEquals(World.Environment.values()[World.Environment.values().length - 1],
                    menu.getCreator().environment());

            click(menu, 16, ClickType.LEFT);
            assertEquals(WorldType.NORMAL, menu.getCreator().type());
            click(menu, 16, ClickType.LEFT);
            assertEquals(WorldType.LARGE_BIOMES, menu.getCreator().type());
            click(menu, 16, ClickType.RIGHT);
            click(menu, 16, ClickType.RIGHT);
            assertEquals(WorldType.FLAT, menu.getCreator().type());
        }
    }

    private Set<BPvPWorld> worlds(String... names) {
        final Set<BPvPWorld> worlds = new LinkedHashSet<>();
        for (String name : names) {
            final BPvPWorld world = mock(BPvPWorld.class);
            when(world.getName()).thenReturn(name);
            worlds.add(world);
        }
        when(handler.getWorlds()).thenReturn(worlds);
        return worlds;
    }

    /** What each content slot shows: a folder or a world, by name. */
    private List<String> contents(AbstractGui gui) {
        final List<String> shown = new ArrayList<>();
        for (int slot : CONTENT) {
            final Item item = gui.getItem(slot);
            if (item instanceof FolderButton) {
                shown.add("folder " + plain(item));
            } else if (item instanceof WorldButton worldButton) {
                shown.add("world " + worldButton.getWorld().getName());
            }
        }
        return shown;
    }

    private void click(AbstractGui gui, int slot, ClickType type) {
        final InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getWhoClicked()).thenReturn(admin);
        when(event.getClick()).thenReturn(type);
        gui.getItem(slot).handleClick(type, admin, event);
    }

    @SuppressWarnings("unchecked")
    private Consumer<Component> listened() {
        final ArgumentCaptor<Consumer<Component>> answer = ArgumentCaptor.forClass(Consumer.class);
        verify(chat).listen(any(), answer.capture());
        return answer.getValue();
    }

    private List<String> drain() {
        final List<String> said = new ArrayList<>();
        String next;
        while ((next = admin.nextMessage()) != null) {
            said.add(next);
        }
        return said;
    }

    private static String plain(Item item) {
        return PlainTextComponentSerializer.plainText()
                .serialize(((ItemView) item.getItemProvider()).getDisplayName());
    }

    private static String clickActions(Item item) {
        return String.valueOf(((ItemView) item.getItemProvider()).getClickActions().values());
    }

    private static String lore(Item item) {
        return String.valueOf(((ItemView) item.getItemProvider()).getLore());
    }
}
