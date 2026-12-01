package me.mykindos.betterpvp.core.item.component.impl.uuid;

import com.google.inject.Guice;
import com.google.inject.Injector;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.client.repository.ClientManager;
import me.mykindos.betterpvp.core.item.ItemFactory;
import org.bukkit.event.EventHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The unique-item listeners are registered by {@link ItemUuidsFeature}. Each must be built once, share one
 * {@link UuidItemTrail}, and between them handle each event exactly once, as UUIDController did alone.
 */
@DisplayName("Wiring the unique-item listeners")
class UuidListenersWiringTest {

    private static final List<Class<?>> LISTENERS = List.of(UUIDController.class, UuidInventoryListener.class,
            UuidWorldListener.class, UuidHolderListener.class);

    @Test
    @DisplayName("Guice builds each listener once, and every listener that keeps state shares one trail")
    void oneInstanceEachAndOneTrail() throws Exception {
        // Bound through providers, so Guice does not inject into the mocks themselves
        final Core core = mock(Core.class);
        final ItemFactory itemFactory = mock(ItemFactory.class);
        final ClientManager clientManager = mock(ClientManager.class);
        final UUIDManager uuidManager = new UUIDManager(mock(UUIDRepository.class));
        final Injector injector = Guice.createInjector(binder -> {
            binder.bind(Core.class).toProvider(() -> core);
            binder.bind(ItemFactory.class).toProvider(() -> itemFactory);
            binder.bind(ClientManager.class).toProvider(() -> clientManager);
            binder.bind(UUIDManager.class).toProvider(() -> uuidManager);
        });

        for (Class<?> listener : LISTENERS) {
            assertSame(injector.getInstance(listener), injector.getInstance(listener),
                    listener.getSimpleName() + " was built twice, so its events would be handled twice");
        }
        assertSame(trailOf(injector.getInstance(UuidInventoryListener.class)),
                trailOf(injector.getInstance(UuidHolderListener.class)),
                "An item picked up in one listener must be known to the one that logs the logout");
    }

    @Test
    @DisplayName("the feature takes each listener, and no event handler is declared twice")
    void eachHandlerOnce() {
        final Set<Class<?>> taken = Arrays.stream(ItemUuidsFeature.class.getDeclaredConstructors())
                .flatMap(constructor -> Arrays.stream(constructor.getParameterTypes()))
                .collect(Collectors.toSet());
        assertTrue(taken.containsAll(LISTENERS), "ItemUuidsFeature misses one of " + LISTENERS);

        final List<String> handlers = new ArrayList<>();
        for (Class<?> listener : LISTENERS) {
            for (Method method : listener.getDeclaredMethods()) {
                if (method.isAnnotationPresent(EventHandler.class)) {
                    handlers.add(method.getName() + "(" + method.getParameterTypes()[0].getSimpleName() + ")");
                }
            }
        }
        assertEquals(new HashSet<>(handlers).size(), handlers.size(), "A handler is declared twice: " + handlers);
        assertEquals(22, handlers.size(), "UUIDController handled 22 events before the split: " + handlers);
    }

    private static Object trailOf(Object listener) throws ReflectiveOperationException {
        final Field field = listener.getClass().getDeclaredField("trail");
        field.setAccessible(true);
        return field.get(listener);
    }
}
