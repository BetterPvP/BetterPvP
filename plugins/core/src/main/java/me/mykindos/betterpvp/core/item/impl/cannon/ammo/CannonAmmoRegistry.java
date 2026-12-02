package me.mykindos.betterpvp.core.item.impl.cannon.ammo;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.item.ItemRegistry;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Indexes every {@link CannonAmmo} that {@link CannonAmmoModule} lists twice: by {@link CannonAmmo#id()} (how a
 * chambered round is persisted) and by {@link CannonAmmo#itemKey()} (how a held item is recognised as loadable).
 * <p>
 * Adding a cannonball type is one class and one line in that module. No cannon, listener or item code has to know
 * about it.
 */
@Singleton
@CustomLog
public class CannonAmmoRegistry {

    private final Map<String, CannonAmmo> byId = new HashMap<>();
    private final Map<String, CannonAmmo> byItemKey = new HashMap<>();
    private final ItemRegistry itemRegistry;

    @Inject
    CannonAmmoRegistry(@NotNull ItemRegistry itemRegistry, @NotNull Set<CannonAmmo> ammunition) {
        this.itemRegistry = itemRegistry;
        for (CannonAmmo ammo : ammunition) {
            byId.put(ammo.id().toLowerCase(Locale.ROOT), ammo);
            byItemKey.put(ammo.itemKey().toLowerCase(Locale.ROOT), ammo);
        }
        log.info("Loaded {} cannon ammo type(s): {}", byId.size(), byId.keySet()).submit();
    }

    /** Resolves a persisted ammo id back to its singleton. */
    public @NotNull Optional<CannonAmmo> byId(@Nullable String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(byId.get(id.toLowerCase(Locale.ROOT)));
    }

    /** Resolves the ammo an item loads, or empty if the item is not a cannonball. */
    public @NotNull Optional<CannonAmmo> byItem(@Nullable ItemInstance item) {
        if (item == null || item.getBaseItem() == null) {
            return Optional.empty();
        }
        final NamespacedKey key = itemRegistry.getKey(item.getBaseItem());
        return key == null ? Optional.empty() : Optional.ofNullable(byItemKey.get(key.toString().toLowerCase(Locale.ROOT)));
    }

    /** The ammo every cannon accepts when an archetype does not restrict its loadout. */
    public @NotNull CannonAmmo getDefault() {
        return byId.get("explosive");
    }
}
