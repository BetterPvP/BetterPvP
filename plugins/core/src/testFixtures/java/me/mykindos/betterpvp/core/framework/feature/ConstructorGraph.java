package me.mykindos.betterpvp.core.framework.feature;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Builds a class from its {@code @Inject} constructor, and what that constructor takes in turn, one instance per type.
 * The harness uses it for core's item classes, which no component of the plugin under test provides, where a Dagger
 * component would need every one of them named up front. It does not read scopes: it keeps one of everything.
 */
public final class ConstructorGraph {

    private final Map<Class<?>, Object> instances = new HashMap<>();

    /** Starts from {@code known}, which is answered as given and never built. */
    public ConstructorGraph(@NotNull Map<Class<?>, Object> known) {
        known.forEach((type, instance) -> {
            if (instance != null) {
                instances.put(type, instance);
            }
        });
    }

    public <T> T get(@NotNull Class<T> type) {
        final Object existing = instances.get(type);
        if (existing != null) {
            return type.cast(existing);
        }
        final T built = build(type);
        instances.put(type, built);
        return built;
    }

    private <T> T build(@NotNull Class<T> type) {
        if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
            throw new IllegalArgumentException("Nothing to build " + type.getName() + " from");
        }
        final Constructor<?> constructor = constructor(type);
        constructor.setAccessible(true);
        final Type[] parameters = constructor.getGenericParameterTypes();
        final Object[] args = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            args[i] = resolve(parameters[i]);
        }
        try {
            final T instance = type.cast(constructor.newInstance(args));
            injectFields(type, instance);
            return instance;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not build " + type.getName(), e);
        }
    }

    private Object resolve(@NotNull Type parameter) {
        if (parameter instanceof ParameterizedType generic && generic.getRawType() == Provider.class) {
            final Class<?> provided = raw(generic.getActualTypeArguments()[0]);
            return (Provider<Object>) () -> get(provided);
        }
        return get(raw(parameter));
    }

    private void injectFields(@NotNull Class<?> type, @NotNull Object instance) throws IllegalAccessException {
        for (Class<?> at = type; at != null && at != Object.class; at = at.getSuperclass()) {
            for (Field field : at.getDeclaredFields()) {
                if (field.isAnnotationPresent(Inject.class) && !Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    field.set(instance, resolve(field.getGenericType()));
                }
            }
        }
    }

    private static Constructor<?> constructor(@NotNull Class<?> type) {
        return Arrays.stream(type.getDeclaredConstructors())
                .filter(constructor -> constructor.isAnnotationPresent(Inject.class))
                .findFirst()
                .or(() -> Arrays.stream(type.getDeclaredConstructors())
                        .filter(constructor -> constructor.getParameterCount() == 0)
                        .findFirst())
                .orElseThrow(() -> new IllegalArgumentException(type.getName() + " has no @Inject constructor"));
    }

    private static Class<?> raw(@NotNull Type type) {
        if (type instanceof Class<?> plain) {
            return plain;
        }
        if (type instanceof ParameterizedType generic) {
            return (Class<?>) generic.getRawType();
        }
        throw new IllegalArgumentException("Cannot build " + type);
    }
}
