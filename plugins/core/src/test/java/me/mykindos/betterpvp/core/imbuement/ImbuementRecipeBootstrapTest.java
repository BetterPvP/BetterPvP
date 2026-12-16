package me.mykindos.betterpvp.core.imbuement;

import me.mykindos.betterpvp.core.item.BaseItem;
import me.mykindos.betterpvp.core.item.ItemFactory;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import me.mykindos.betterpvp.core.item.component.impl.socketables.Socketable;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableContainerComponent;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableItem;
import me.mykindos.betterpvp.core.item.component.impl.socketables.SocketableRegistry;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The Imbuement Pedestal's socketing recipes")
class ImbuementRecipeBootstrapTest {

    private final Map<NamespacedKey, BaseItem> items = new LinkedHashMap<>();
    private final List<BiConsumer<NamespacedKey, BaseItem>> itemCallbacks = new ArrayList<>();
    private final List<Consumer<SocketableItem>> socketableCallbacks = new ArrayList<>();
    private final Set<SocketableItem> socketableItems = new HashSet<>();
    private final Set<String> recipes = new TreeSet<>();
    private final Set<BaseItem> takeRunes = Collections.newSetFromMap(new IdentityHashMap<>());

    private final BaseItem sword = holder(true);
    private final BaseItem helmet = holder(false);
    private final BaseItem stick = mock(BaseItem.class);
    private final SocketableItem coreRune = socketableItem();
    private final SocketableItem pluginRune = socketableItem();

    private final ImbuementRecipeBootstrap bootstrap;

    ImbuementRecipeBootstrapTest() {
        when(stick.getComponent(SocketableContainerComponent.class)).thenReturn(Optional.empty());

        final ItemRegistry itemRegistry = mock(ItemRegistry.class);
        when(itemRegistry.getItems()).thenAnswer(invocation -> Map.copyOf(items));
        when(itemRegistry.getKey(any())).thenAnswer(invocation -> items.entrySet().stream()
                .filter(entry -> entry.getValue() == invocation.getArgument(0))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null));
        doAnswer(invocation -> itemCallbacks.add(invocation.getArgument(0)))
                .when(itemRegistry).addRegisterCallback(any());

        final SocketableRegistry socketableRegistry = mock(SocketableRegistry.class);
        when(socketableRegistry.getItems()).thenAnswer(invocation -> Set.copyOf(socketableItems));
        doAnswer(invocation -> socketableCallbacks.add(invocation.getArgument(0)))
                .when(socketableRegistry).addRegisterCallback(any());

        final ImbuementRecipeRegistry recipeRegistry = mock(ImbuementRecipeRegistry.class);
        doAnswer(invocation -> recipes.add(invocation.<NamespacedKey>getArgument(0).toString()))
                .when(recipeRegistry).registerRecipe(any(), any());

        bootstrap = new ImbuementRecipeBootstrap(itemRegistry, mock(ItemFactory.class), recipeRegistry,
                socketableRegistry);
    }

    @Test
    @DisplayName("socket core's runes into the items registered before start-up")
    void coreRunesAtStartUp() {
        registerItem("core", "sword", sword);
        registerItem("core", "helmet", helmet);
        registerItem("core", "stick", stick);
        registerItem("core", "core_rune", coreRune);
        socketableItems.add(coreRune);

        bootstrap.register();

        assertEquals(Set.of("core:sword_core_rune"), recipes);
    }

    @Test
    @DisplayName("socket a plugin's socketable, registered after start-up, into every item that can hold it")
    void pluginSocketableAfterStartUp() {
        registerItem("core", "sword", sword);
        registerItem("core", "helmet", helmet);
        registerItem("core", "stick", stick);
        bootstrap.register();

        registerItem("champions", "plugin_rune", pluginRune);
        registerSocketable(pluginRune);

        assertEquals(Set.of("core:sword_plugin_rune"), recipes);
    }

    @Test
    @DisplayName("socket a plugin's socketable registered before its item, once the item is")
    void pluginSocketableBeforeItsItem() {
        registerItem("core", "sword", sword);
        bootstrap.register();

        registerSocketable(pluginRune);
        assertEquals(Set.of(), recipes);
        registerItem("champions", "plugin_rune", pluginRune);

        assertEquals(Set.of("core:sword_plugin_rune"), recipes);
    }

    @Test
    @DisplayName("socket a plugin's socketable into an item with sockets registered later still")
    void holderRegisteredLater() {
        bootstrap.register();
        registerItem("champions", "plugin_rune", pluginRune);
        registerSocketable(pluginRune);

        registerItem("clans", "axe", holder(true));

        assertEquals(Set.of("clans:axe_plugin_rune"), recipes);
    }

    private void registerItem(String namespace, String key, BaseItem item) {
        final NamespacedKey namespacedKey = new NamespacedKey(namespace, key);
        items.put(namespacedKey, item);
        itemCallbacks.forEach(callback -> callback.accept(namespacedKey, item));
    }

    private void registerSocketable(SocketableItem item) {
        socketableItems.add(item);
        socketableCallbacks.forEach(callback -> callback.accept(item));
    }

    private BaseItem holder(boolean takesRunes) {
        final BaseItem holder = mock(BaseItem.class);
        when(holder.getComponent(SocketableContainerComponent.class))
                .thenReturn(Optional.of(new SocketableContainerComponent(1, 1)));
        if (takesRunes) {
            takeRunes.add(holder);
        }
        return holder;
    }

    private SocketableItem socketableItem() {
        final Socketable socketable = mock(Socketable.class);
        when(socketable.canApply(any())).thenAnswer(invocation -> takeRunes.contains(invocation.getArgument(0)));
        final SocketableItem item = mock(SocketableItem.class);
        when(item.getSocketable()).thenReturn(socketable);
        when(item.getComponent(SocketableContainerComponent.class)).thenReturn(Optional.empty());
        return item;
    }
}
