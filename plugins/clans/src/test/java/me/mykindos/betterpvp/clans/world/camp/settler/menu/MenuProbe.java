package me.mykindos.betterpvp.clans.world.camp.settler.menu;

import io.papermc.paper.InternalAPIBridge;
import me.mykindos.betterpvp.core.inventory.gui.AbstractGui;
import me.mykindos.betterpvp.core.inventory.item.Item;
import me.mykindos.betterpvp.core.inventory.item.ItemProvider;
import me.mykindos.betterpvp.core.inventory.item.impl.SimpleItem;
import me.mykindos.betterpvp.core.inventory.window.AbstractSingleWindow;
import me.mykindos.betterpvp.core.inventory.window.WindowManager;
import me.mykindos.betterpvp.core.utilities.model.item.ItemView;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.mockito.MockedStatic;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static me.mykindos.betterpvp.clans.testing.Messages.mentions;
import static me.mykindos.betterpvp.clans.testing.Messages.text;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Reads the items a menu holds and clicks them, without opening a window. */
public final class MenuProbe {

    private MenuProbe() {
    }

    /**
     * Loads the menu framework's constants, which build an empty item stack once, against a stand-in server. Call
     * before building any menu.
     */
    public static void load() {
        final InternalAPIBridge api = mock(InternalAPIBridge.class);
        when(api.createEmptyStack()).thenReturn(mock(ItemStack.class));
        try (MockedStatic<InternalAPIBridge> bridge = mockStatic(InternalAPIBridge.class)) {
            bridge.when(InternalAPIBridge::get).thenReturn(api);
            Class.forName(ItemProvider.class.getName(), true, ItemProvider.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** The menu {@code player} has open, once one was shown for real. */
    public static AbstractGui opened(Player player) {
        return ((AbstractSingleWindow) WindowManager.getInstance().getOpenWindow(player)).getGui();
    }

    public static Optional<ItemView> view(AbstractGui gui, int slot) {
        final Item item = gui.getItem(slot);
        if (item instanceof SimpleItem simple && simple.getItemProvider() instanceof ItemView view) {
            return Optional.of(view);
        }
        return Optional.empty();
    }

    /** The slot whose item's name mentions translation key {@code key}. */
    public static Optional<Integer> slotNamed(AbstractGui gui, String key) {
        for (int slot = 0; slot < gui.getSize(); slot++) {
            final Optional<ItemView> view = view(gui, slot);
            if (view.isPresent() && view.get().getDisplayName() != null && mentions(view.get().getDisplayName(), key)) {
                return Optional.of(slot);
            }
        }
        return Optional.empty();
    }

    public static ItemView named(AbstractGui gui, String key) {
        return view(gui, slotNamed(gui, key).orElseThrow(() -> new AssertionError("no item named " + key))).orElseThrow();
    }

    /** Every item in the menu that is not background. */
    public static List<ItemView> views(AbstractGui gui) {
        final List<ItemView> views = new ArrayList<>();
        for (int slot = 0; slot < gui.getSize(); slot++) {
            view(gui, slot).ifPresent(views::add);
        }
        return views;
    }

    public static boolean loreMentions(ItemView view, String key) {
        return view.getLore().stream().anyMatch(line -> mentions(line, key));
    }

    public static String loreText(ItemView view) {
        final StringBuilder builder = new StringBuilder();
        view.getLore().forEach(line -> builder.append(text(line)).append('\n'));
        return builder.toString();
    }

    public static void click(AbstractGui gui, int slot, Player player, ClickType type) {
        final InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getClick()).thenReturn(type);
        gui.getItem(slot).handleClick(type, player, event);
    }

    public static void click(AbstractGui gui, String key, Player player) {
        click(gui, slotNamed(gui, key).orElseThrow(() -> new AssertionError("no item named " + key)), player,
                ClickType.LEFT);
    }

    /**
     * Builds {@code type} through its injected constructor. Each given dependency fills one parameter of its type and
     * every other parameter gets a mock. Fails when a given dependency fills no parameter.
     */
    public static <T> T build(Class<T> type, Object... given) {
        return build(type, false, given);
    }

    /** As {@link #build(Class, Object...)}, but fails when any parameter is left for a mock. */
    public static <T> T buildExactly(Class<T> type, Object... given) {
        return build(type, true, given);
    }

    private static <T> T build(Class<T> type, boolean exactly, Object... given) {
        // Injected constructors are package-private, so look past the public ones
        final Constructor<?> constructor = Arrays.stream(type.getDeclaredConstructors())
                .max(Comparator.comparingInt(Constructor::getParameterCount))
                .orElseThrow();
        constructor.setAccessible(true);
        final List<Object> unused = new ArrayList<>(Arrays.asList(given));
        final Object[] args = new Object[constructor.getParameterCount()];
        for (int i = 0; i < args.length; i++) {
            final Class<?> parameter = constructor.getParameterTypes()[i];
            final Optional<Object> match = unused.stream().filter(parameter::isInstance).findFirst();
            if (match.isPresent()) {
                unused.remove(match.get());
                args[i] = match.get();
            } else if (exactly) {
                throw new AssertionError(type.getSimpleName() + " takes a " + parameter.getSimpleName()
                        + " the test did not give");
            } else {
                args[i] = mock(parameter);
            }
        }
        if (!unused.isEmpty()) {
            throw new AssertionError(type.getSimpleName() + " takes nothing for " + unused);
        }
        try {
            return type.cast(constructor.newInstance(args));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
