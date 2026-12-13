package me.mykindos.betterpvp.clans.world.resource;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.clans.world.resource.archetype.FishingArchetype;
import me.mykindos.betterpvp.clans.world.resource.archetype.OreArchetype;
import me.mykindos.betterpvp.clans.world.resource.archetype.PersonalOreArchetype;
import me.mykindos.betterpvp.clans.world.resource.archetype.TreeArchetype;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Every {@link ResourceArchetype}, indexed by {@link ResourceArchetype#id()}.
 */
@Singleton
@CustomLog
public class ResourceArchetypeRegistry {

    private final Map<String, ResourceArchetype> byId = new HashMap<>();

    @Inject
    ResourceArchetypeRegistry(FishingArchetype fishing, OreArchetype ore, PersonalOreArchetype personalOre,
                              TreeArchetype tree) {
        for (ResourceArchetype archetype : List.of(fishing, ore, personalOre, tree)) {
            byId.put(archetype.id().toLowerCase(Locale.ROOT), archetype);
        }
        log.info("Loaded {} resource archetype(s): {}", byId.size(), byId.keySet()).submit();
    }

    public @NotNull Optional<ResourceArchetype> get(@NotNull String id) {
        return Optional.ofNullable(byId.get(id.toLowerCase(Locale.ROOT)));
    }
}
