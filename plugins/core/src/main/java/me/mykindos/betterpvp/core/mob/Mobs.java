package me.mykindos.betterpvp.core.mob;

import dev.brauw.golem.api.mob.Anima;
import dev.brauw.golem.api.mob.Mob;
import dev.brauw.golem.api.mob.MobType;
import dev.brauw.golem.api.mob.Value;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.combat.events.DamageEvent;
import me.mykindos.betterpvp.core.loot.LootTable;
import me.mykindos.betterpvp.core.loot.listener.EntityLootController;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The mobs that our plugins make with Golem, and those of Golem's mob files, by their names. A name is that of the mob's type
 * without the plugin in front, or that of its file, and upper and lower case are the same.
 * <p>
 * Golem starts after Core, and a server can have its mobs module off. There are no mobs then, and nothing spawns.
 */
@Singleton
@CustomLog
public class Mobs {

    /** What a mob was spawned with. One of a plugin has it from the moment it gets its parts, and one of a file right after. */
    public static final Value<Integer> LEVEL = Value.number("core:level", 1).saved();

    private static final NamespacedKey RUN = new NamespacedKey("core", "run");

    private final Core core;
    private final Provider<Optional<Anima>> anima;
    private final Map<String, MobType> types = new HashMap<>();
    private final Set<String> missing = new HashSet<>();
    /** The mobs of a plugin that the log already told have a file as well. */
    private final Set<String> doubles = new HashSet<>();
    /** Different each time the server starts. */
    private final String run = UUID.randomUUID().toString();

    @Inject
    Mobs(Core core, Provider<Optional<Anima>> anima) {
        this.core = core;
        this.anima = anima;
    }

    /**
     * Makes a plugin's mobs known, until it is disabled. Their parts can listen to {@link DamageEvent}, which tells of every
     * hit on them.
     *
     * @throws IllegalArgumentException when two mobs have the same name
     */
    public void register(@NotNull Plugin plugin, @NotNull Collection<MobType> mobs) {
        final Anima golem = anima.get().orElseThrow(() -> new IllegalStateException("Golem's mobs module is off, so " + plugin.getName() + " can't add its mobs"));
        // Parts can only listen to an event that Golem was told of before
        golem.aboutEntity(core, DamageEvent.class, DamageEvent::getDamagee);
        for (MobType mob : mobs) {
            final MobType other = types.putIfAbsent(name(mob.getKey().getKey()), mob);
            if (other != null) {
                throw new IllegalArgumentException("There are two mobs with the name of " + mob);
            }
            golem.register(plugin, mob);
        }
    }

    /** Spawns a mob of level 1 or more. When there is none with this name, the log says so once and nothing spawns. */
    public Optional<Mob> spawn(@NotNull String name, @NotNull Location at, int level) {
        final Optional<MobType> type = type(name(name));
        if (type.isEmpty()) {
            if (missing.add(name(name))) {
                log.warn("There is no mob named {}, so none spawns", name).submit();
            }
            return Optional.empty();
        }
        final Anima golem = anima.get().orElseThrow();
        // A mob with saved data isn't new to Golem, and one of a file would skip what it does when it spawns
        final boolean file = !isRegistered(name);
        final Optional<Mob> mob = level > 1 && !file ? golem.spawn(type.get(), at, saved(at, level)) : golem.spawn(type.get(), at);
        mob.ifPresent(spawned -> {
            if (level > 1 && file) {
                spawned.set(LEVEL, level);
            }
            spawned.getEntity().getPersistentDataContainer().set(RUN, PersistentDataType.STRING, run);
        });
        return mob;
    }

    /** The same, and it also drops what the table gives. */
    public Optional<Mob> spawn(@NotNull String name, @NotNull Location at, int level, @NotNull LootTable loot) {
        final Optional<Mob> mob = spawn(name, at, level);
        mob.ifPresent(spawned -> EntityLootController.bind(spawned.getEntity(), loot));
        return mob;
    }

    /** The mob that an entity is, or nothing for any other. */
    public Optional<Mob> find(@NotNull Entity entity) {
        return anima.get().flatMap(golem -> golem.mob(entity));
    }

    /** All mobs in loaded chunks. */
    public Stream<Mob> all() {
        return Bukkit.getWorlds().stream()
                .flatMap(world -> world.getEntitiesByClass(org.bukkit.entity.Mob.class).stream())
                .flatMap(entity -> find(entity).stream());
    }

    public boolean is(@NotNull Entity entity, @NotNull String name) {
        return find(entity).filter(mob -> name(mob).equals(name(name))).isPresent();
    }

    /** The name of a mob, in lower case. */
    public static @NotNull String name(@NotNull Mob mob) {
        return mob.getType().getKey().getKey();
    }

    /** Whether a plugin registered one with this name. A file doesn't count. */
    public boolean isRegistered(@NotNull String name) {
        return types.containsKey(name(name));
    }

    /** Whether it was spawned here, by this start of the server or an earlier one. */
    boolean isSpawnedHere(@NotNull Entity entity) {
        return entity.getPersistentDataContainer().has(RUN, PersistentDataType.STRING);
    }

    /** Whether it was spawned here before the server started this time, and was saved with its world. */
    boolean isLeftOver(@NotNull Entity entity) {
        final String spawnedIn = entity.getPersistentDataContainer().get(RUN, PersistentDataType.STRING);
        return spawnedIn != null && !spawnedIn.equals(run);
    }

    /** The one of a plugin, or else that of a file. Golem has those in memory, and only its reload reads the files again. */
    private Optional<MobType> type(String name) {
        final Optional<MobType> file = anima.get().flatMap(golem -> golem.type("golem:" + name));
        final MobType registered = types.get(name);
        if (registered == null) {
            return file;
        }
        if (file.isPresent() && doubles.add(name)) {
            log.warn("There is a mob file {}, but the mob {} of a plugin has that name too and spawns instead", name, registered).submit();
        }
        return Optional.of(registered);
    }

    private static String name(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /** What a mob that only remembers its level is saved as, so that its parts have that from the start. */
    private static byte[] saved(Location at, int level) {
        final PersistentDataContainer data = at.getWorld().getPersistentDataContainer().getAdapterContext().newPersistentDataContainer();
        data.set(LEVEL.key(), PersistentDataType.INTEGER, level);
        try {
            return data.serializeToBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
