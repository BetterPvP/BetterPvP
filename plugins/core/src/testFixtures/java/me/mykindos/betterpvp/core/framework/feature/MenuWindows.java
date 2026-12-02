package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.inventory.InvUI;
import me.mykindos.betterpvp.core.inventory.inventoryaccess.component.ComponentWrapper;
import me.mykindos.betterpvp.core.inventory.window.AbstractWindow;
import me.mykindos.betterpvp.core.inventory.window.Window;
import me.mykindos.betterpvp.core.inventory.window.WindowManager;
import net.bytebuddy.agent.ByteBuddyAgent;
import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginLoader;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.logging.Logger;

import static net.bytebuddy.matcher.ElementMatchers.is;
import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Lets a test open real menu windows under MockBukkit.
 * <p>
 * InvUI keeps one plugin for the whole JVM and reads it as the window classes load, so a window opened before it has
 * one fails their class initialisation, and every later window in the same JVM fails with it. MockBukkit starts a new
 * server for each test, and InvUI's and the window manager's listeners only reach the server they were registered on.
 * Call {@link #open()} after starting MockBukkit: it gives InvUI a stand-in plugin that never disables, and registers
 * those listeners on the current server. {@link #shown} and {@link #click} then read and click the window a menu opened.
 */
public final class MenuWindows {

    private static PluginLoader loader;
    private static boolean opensThroughMockBukkit;
    private static final Plugin STAND_IN = standIn();
    private static Server listening;

    private MenuWindows() {
    }

    public static synchronized void open() {
        // Menu items are drawn through item views, which read a material's default attribute modifiers
        MockBukkitGaps.fillDefaultAttributeModifiers();
        openThroughMockBukkit();
        final InvUI invUi = InvUI.getInstance();
        final Plugin plugin = pluginOf(invUi);
        final Server server = Bukkit.getServer();
        if (server == listening) {
            return;
        }
        // Registering a listener goes through the plugin's loader and server, which have to be the current ones
        loader = MockBukkit.createMockPlugin().getPluginLoader();
        server.getPluginManager().registerEvents(invUi, plugin);
        if (windowManagerStarted()) {
            server.getPluginManager().registerEvents(WindowManager.getInstance(), plugin);
        } else {
            // The window manager registers itself on the current server as it starts
            WindowManager.getInstance();
        }
        listening = server;
    }

    /**
     * The inventory of the window a player has open.
     */
    public static Inventory shown(Player player) {
        final Window window = WindowManager.getInstance().getOpenWindow(player);
        if (window == null) {
            throw new IllegalStateException(player.getName() + " has no window open");
        }
        try {
            final Method inventories = AbstractWindow.class.getDeclaredMethod("getInventories");
            inventories.setAccessible(true);
            return ((Inventory[]) inventories.invoke(window))[0];
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("AbstractWindow no longer has getInventories()", exception);
        }
    }

    /**
     * Clicks a slot of the window a player has open, through the server's event pipeline as a real click arrives.
     * MockBukkit's own inventory views can't convert slots, so the click comes from a view of the window's inventory.
     */
    public static InventoryClickEvent click(Player player, int slot, ClickType click) {
        final Inventory top = shown(player);
        final InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(top);
        when(view.getBottomInventory()).thenReturn(player.getInventory());
        when(view.getPlayer()).thenReturn(player);
        when(view.convertSlot(slot)).thenReturn(slot);
        when(view.getInventory(slot)).thenReturn(top);
        when(view.getSlotType(slot)).thenReturn(InventoryType.SlotType.CONTAINER);
        // The clicked item and the cursor are read and written live, so a click picks up or puts down as in game
        when(view.getItem(slot)).thenAnswer(invocation -> top.getItem(slot));
        when(view.getCursor()).thenAnswer(invocation -> player.getItemOnCursor());
        doAnswer(invocation -> {
            player.setItemOnCursor(invocation.getArgument(0));
            return null;
        }).when(view).setCursor(any());
        final InventoryClickEvent event = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, slot, click,
                InventoryAction.PICKUP_ALL);
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }

    /**
     * InvUI opens a window through the server's internals, which aren't on the test classpath, so loading them fails
     * for the rest of the JVM. Windows open through MockBukkit's {@code openInventory} instead, which fires the same
     * open and close events InvUI listens for.
     */
    private static void openThroughMockBukkit() {
        if (opensThroughMockBukkit) {
            return;
        }
        new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .type(is(AbstractWindow.class))
                .transform((builder, type, loader, module, domain) -> builder
                        .visit(Advice.to(OpensThroughMockBukkit.class).on(named("openInventory")))
                        .visit(Advice.to(RetitlesWithoutThePacket.class)
                                .on(named("changeTitle").and(takesArguments(ComponentWrapper.class)))))
                .installOn(ByteBuddyAgent.install());
        opensThroughMockBukkit = true;
    }

    /** Skips the method's body and opens the window's first inventory for the viewer through MockBukkit. */
    static final class OpensThroughMockBukkit {

        private OpensThroughMockBukkit() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean open(@Advice.This Object window, @Advice.Argument(0) Player viewer) throws Exception {
            final Method inventories = AbstractWindow.class.getDeclaredMethod("getInventories");
            inventories.setAccessible(true);
            viewer.openInventory(((Inventory[]) inventories.invoke(window))[0]);
            return true;
        }
    }

    /**
     * A menu that switches tabs renames its open window, which sends a packet through the server's internals. The
     * window keeps the new title and skips the packet.
     */
    static final class RetitlesWithoutThePacket {

        private RetitlesWithoutThePacket() {
        }

        @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
        static boolean retitle(@Advice.This Object window, @Advice.Argument(0) Object title) throws Exception {
            final Field field = AbstractWindow.class.getDeclaredField("title");
            field.setAccessible(true);
            field.set(window, title);
            return true;
        }
    }

    private static Plugin pluginOf(InvUI invUi) {
        try {
            final Field field = InvUI.class.getDeclaredField("plugin");
            field.setAccessible(true);
            if (field.get(invUi) == null) {
                // Set directly: setPlugin would register InvUI's listener a second time on this server
                field.set(invUi, STAND_IN);
            }
            return (Plugin) field.get(invUi);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("InvUI no longer keeps its plugin in a field named 'plugin'", exception);
        }
    }

    private static boolean windowManagerStarted() {
        try {
            final Field field = WindowManager.class.getDeclaredField("instance");
            field.setAccessible(true);
            return field.get(null) != null;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("WindowManager no longer keeps its instance in a field named 'instance'",
                    exception);
        }
    }

    private static Plugin standIn() {
        final Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn("MenuWindows");
        when(plugin.namespace()).thenReturn("menuwindows");
        when(plugin.isEnabled()).thenReturn(true);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("MenuWindows"));
        // MockBukkit names the plugin from its description when a menu's click handler throws
        when(plugin.getDescription()).thenReturn(new PluginDescriptionFile("MenuWindows", "1.0", "MenuWindows"));
        when(plugin.getPluginLoader()).thenAnswer(invocation -> loader);
        when(plugin.getServer()).thenAnswer(invocation -> Bukkit.getServer());
        return plugin;
    }
}
