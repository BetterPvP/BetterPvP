package me.mykindos.betterpvp.core.item.impl.cannon.model;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import me.mykindos.betterpvp.core.scene.SceneObject;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectFactoryManager;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

/**
 * Makes cannons spawnable through the generic scene tooling ({@code /npc spawn cannon <archetype>}) and supplies
 * {@link CannonProp} with the factory reference every scene entity carries. Each archetype id is a spawnable type.
 */
@Singleton
public class CannonFactory extends SceneObjectFactory {

    private final Provider<CannonService> service;
    private final CannonArchetypeRegistry archetypes;
    private final SceneObjectFactoryManager factoryManager;

    @Inject
    CannonFactory(SceneObjectRegistry registry, SceneObjectFactoryManager factoryManager,
                  CannonArchetypeRegistry archetypes, Provider<CannonService> service) {
        super("cannon", registry);
        this.archetypes = archetypes;
        this.service = service;
        this.factoryManager = factoryManager;
    }

    /** Saved cannons are re-created through the factory registered under "cannon", so it has to be there first. */
    public void start() {
        factoryManager.addObject("cannon", this);
    }

    public void stop() {
        factoryManager.removeObject("cannon");
    }

    @Override
    public String[] getTypes() {
        return archetypes.ids();
    }

    @Override
    public SceneObject spawnDefault(@NotNull Location location, @NotNull String type) {
        // Command-spawned cannons are player-placed as far as persistence is concerned: they must still be there after
        // a restart, because nothing else would re-create them.
        return service.get().spawn(null, location, type, CannonProperties.normal(), true);
    }
}
