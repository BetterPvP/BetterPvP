package me.mykindos.betterpvp.core.item.component.impl.socketables;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registry that tracks all registered runes.
 * Used for serialization and deserialization of runes.
 */
@Singleton
@CustomLog
public class SocketableRegistry {

    private final Map<NamespacedKey, Socketable> runes = new HashMap<>();
    
    @Inject
    SocketableRegistry(Set<Socketable> socketables) {
        socketables.forEach(this::registerRune);
    }
    
    /**
     * Registers a rune with the registry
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
        return Optional.ofNullable(runes.get(key));
    }
    
    /**
     * Gets all registered runes
     *
     * @return Set of all registered runes
     */
    public Set<Socketable> getAllRunes() {
        return Set.copyOf(runes.values());
    }
} 