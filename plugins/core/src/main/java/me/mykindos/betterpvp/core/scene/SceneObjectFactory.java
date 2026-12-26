package me.mykindos.betterpvp.core.scene;

import lombok.Getter;
import me.mykindos.betterpvp.core.models.Models;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.jetbrains.annotations.NotNull;

import java.util.function.Function;

/**
 * Abstract factory for command-spawnable {@link SceneObject} types.
 * <p>
 * Factories are registered with {@link SceneObjectFactoryManager} and are invoked
 * by the {@code /npc spawn} (and similar) commands. Every object spawned through
 * a factory is automatically initialized and registered with {@link SceneObjectRegistry}.
 * <p>
 * For data-point / world-load driven spawning, use
 * {@link me.mykindos.betterpvp.core.world.content.WorldContent} instead.
 */
@Getter
public abstract class SceneObjectFactory {

    private final String name;
    protected final SceneObjectRegistry registry;

    protected SceneObjectFactory(@NotNull String name, @NotNull SceneObjectRegistry registry) {
        this.name = name;
        this.registry = registry;
    }

    /** What the objects are dressed with. */
    public Models getModels() {
        return registry.getModels();
    }

    /**
     * Returns the type identifiers this factory recognizes (used by commands for tab-complete).
     */
    public abstract String[] getTypes();

    /**
     * Spawns a scene object of the given type at the given location and registers it.
     *
     * @param location the spawn location
     * @param type     the type string (must be one of {@link #getTypes()})
     * @return the newly spawned, registered scene object
     */
    public abstract SceneObject spawnDefault(@NotNull Location location, @NotNull String type);

    /**
     * Initializes {@code object} with {@code entity} and registers it with the registry.
     * Use this in {@link #spawnDefault} implementations (and from loaders) to ensure the
     * two-phase init and registration always happen together in the correct order.
     * <p>
     * Works for any {@link SceneObject} - prop, NPC, mob, or display - so a single factory
     * can spawn a mix of object kinds.
     *
     * @param object the uninitialized scene object
     * @param entity the entity to bind
     * @param <T>    the concrete scene object type
     * @return the same object, now initialized and registered
     */
    public <T extends SceneObject> T spawn(@NotNull T object, @NotNull Entity entity) {
        object.init(entity);
        registry.register(object);
        return object;
    }

    /**
     * Registers {@code object} as <b>chunk-managed</b>: dormant until its anchor chunk's entities load, then spawned via
     * {@code entityFactory} and re-spawned across chunk cycles by {@code SceneMaterializationController}. Prefer this
     * over {@link #spawn(SceneObject, Entity)} for objects outside force-loaded chunks so they survive players leaving
     * and returning to render range.
     *
     * @param object        the uninitialized scene object
     * @param anchor        where the object lives
     * @param entityFactory builds the backing entity at the anchor; invoked on every materialization
     * @param <T>           the concrete scene object type
     * @return the same object, now configured and registered
     */
    public <T extends SceneObject> T spawn(@NotNull T object, @NotNull Location anchor,
                                           @NotNull Function<Location, Entity> entityFactory) {
        object.configureMaterialization(anchor, entityFactory);
        registry.register(object);
        return object;
    }

    /**
     * Spawns a temporary entity at the given location.
     * @param location the location to spawn at
     * @return the spawned entity
     */
    public Entity backingEntity(@NotNull Location location) {
        return location.getWorld().spawn(location, Pig.class, spawned -> {
            spawned.setAI(false);
            spawned.setInvulnerable(true);
            spawned.setCollidable(false);
            spawned.setPersistent(false);
            spawned.setInvisible(true);
            spawned.setSilent(true);
        });
    }

}
