package me.mykindos.betterpvp.core.loot.serialization;

import com.google.common.base.Preconditions;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Static registry mapping loot entry type strings to their {@link LootEntryParser}s.
 * <p>
 * Core's own types ("dropped_item", "given_item", "dropped_coin", "given_coin", "entity_spawn") are
 * parsed by {@link LootTableDeserializer}, which holds the services they need. Other modules register their types
 * in {@code onLoad()} to guarantee they are present before loot tables are loaded during
 * Core's {@code onEnable()}.
 * <p>
 * Example (in a module's plugin class):
 * <pre>{@code
 * @Override
 * public void onLoad() {
 *     LootEntryRegistry.register("given_clan_energy", (obj, strategy) -> { ... });
 * }
 * }</pre>
 */
public final class LootEntryRegistry {

    private static final Map<String, LootEntryParser> PARSERS = new HashMap<>();

    private LootEntryRegistry() {
    }

    /**
     * Registers a parser for the given loot entry type string.
     * Should be called in {@code onLoad()} to ensure registration before loot tables load.
     *
     * @param type   The type string as it appears in the JSON (e.g. {@code "given_clan_energy"}).
     * @param parser The parser that constructs the loot instance from a JSON entry object.
     * @throws IllegalArgumentException if a parser for this type is already registered.
     */
    public static void register(@NotNull String type, @NotNull LootEntryParser parser) {
        Preconditions.checkArgument(!PARSERS.containsKey(type),
                "A loot entry parser for type '%s' is already registered.", type);
        PARSERS.put(type, parser);
    }

    /** Removes the parser for {@code type}, so the plugin that registered it can load again. */
    public static void unregister(@NotNull String type) {
        PARSERS.remove(type);
    }

    /**
     * Returns the parser registered for the given type, if any.
     */
    public static Optional<LootEntryParser> get(@NotNull String type) {
        return Optional.ofNullable(PARSERS.get(type));
    }

}
