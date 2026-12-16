package me.mykindos.betterpvp.core.item.component.impl.socketables;

import com.google.common.base.Preconditions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Every socketable the server knows, and the item each one comes as.
 * <p>
 * Core's runes and gems arrive through {@code SocketablesModule}. A plugin registers its own with
 * {@link #register(Socketable, SocketableItem)}, which it reaches through {@code CoreServices}. Items are read
 * against this registry, so a plugin registers its socketables before any item holding them is loaded.
 */
@Singleton
@CustomLog
public class SocketableRegistry {

    private final Map<NamespacedKey, Socketable> runes = new ConcurrentHashMap<>();
    private final Map<NamespacedKey, SocketableItem> items = new ConcurrentHashMap<>();
    /** Old keys of socketables that were renamed or merged, so items holding them still load. */
    private final Map<NamespacedKey, Socketable> aliases = new ConcurrentHashMap<>();
    private final List<Consumer<SocketableItem>> onRegisterCallbacks = new CopyOnWriteArrayList<>();

    @Inject
    SocketableRegistry(Set<Socketable> socketables, Set<SocketableItem> items) {
        socketables.forEach(this::registerRune);
        items.forEach(item -> this.items.put(item.getSocketable().getKey(), item));
    }

    /**
     * Registers a socketable together with the item it comes as. Anything listening, such as the Imbuement
     * Pedestal's recipes, learns of it at once.
     * <p>
     * The item itself is registered with the item registry as any other item, through the plugin's feature content.
     *
     * @param socketable the socketable
     * @param item       the item it comes as, which must hold {@code socketable}
     */
    public void register(@NotNull Socketable socketable, @NotNull SocketableItem item) {
        Preconditions.checkArgument(item.getSocketable() == socketable,
                "Item %s holds a different socketable than %s", item, socketable.getKey());
        registerRune(socketable);
        items.put(socketable.getKey(), item);
        for (Consumer<SocketableItem> callback : onRegisterCallbacks) {
            callback.accept(item);
        }
    }

    /**
     * Runs {@code callback} for every socketable item registered from now on.
     */
    public void addRegisterCallback(@NotNull Consumer<SocketableItem> callback) {
        onRegisterCallbacks.add(callback);
    }

    /**
     * Registers a rune with the registry, without an item. Saved items can hold it, but it can't be socketed.
     *
     * @param socketable The rune to register
     */
    public void registerRune(@NotNull Socketable socketable) {
        runes.put(socketable.getKey(), socketable);
        log.info("Registered rune: " + socketable.getName()).submit();
    }

    /**
     * Gets a rune by its key
     *
     * @param key The rune key
     * @return Optional containing the rune if found
     */
    public Optional<Socketable> getRune(@NotNull NamespacedKey key) {
        final Socketable rune = runes.get(key);
        return Optional.ofNullable(rune != null ? rune : aliases.get(key));
    }

    /**
     * Makes {@code alias}, a key items once saved a socketable under, load as {@code socketable}. The alias isn't
     * listed with the registered runes, and an item that loads through it saves {@code socketable}'s own key.
     *
     * @param alias      the old key
     * @param socketable the socketable it now loads as
     */
    public void registerAlias(@NotNull NamespacedKey alias, @NotNull Socketable socketable) {
        Preconditions.checkArgument(!alias.equals(socketable.getKey()), "Socketable key %s can't be an alias of itself",
                alias);
        aliases.put(alias, socketable);
        log.info("Registered rune alias: " + alias + " -> " + socketable.getKey()).submit();
    }

    /**
     * Gets all registered runes
     *
     * @return Set of all registered runes
     */
    public Set<Socketable> getAllRunes() {
        return Set.copyOf(runes.values());
    }

    /**
     * @return the item of every socketable that has one
     */
    public Set<SocketableItem> getItems() {
        return Set.copyOf(items.values());
    }
}
