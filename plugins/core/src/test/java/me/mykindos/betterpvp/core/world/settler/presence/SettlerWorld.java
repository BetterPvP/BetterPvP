package me.mykindos.betterpvp.core.world.settler.presence;

import com.destroystokyo.paper.entity.Pathfinder;
import com.github.retrooper.packetevents.PacketEvents;
import dev.brauw.golem.api.Animations;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.Wearer;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.mob.Mobs;
import me.mykindos.betterpvp.core.models.Models;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.mockito.MockedStatic;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * A mocked world with players, Golem's models and Golem's mobs, whose bodies all stand at one position that a test moves.
 * Close it after each test.
 */
final class SettlerWorld implements AutoCloseable {

    final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    final World world = mock(World.class);
    final Models models = mock(Models.class);
    final Wearer wearer = mock(Wearer.class);
    final ShownModel model = mock(ShownModel.class);
    final Animations animations = mock(Animations.class);
    final Mobs mobs = mock(Mobs.class);
    final SceneObjectRegistry registry = registry(models);

    private final List<Player> players = new ArrayList<>();
    private final Map<Entity, GolemMob> golem = new HashMap<>();
    private final Set<Entity> modelled = new HashSet<>();
    private Location position = new Location(world, 0.5, 64, 0.5);
    private long now = 1_000_000L;

    /** The latest body. */
    Mob body;
    Pathfinder pathfinder;

    SettlerWorld() {
        when(world.getNearbyPlayers(any(Location.class), anyDouble())).thenAnswer(invocation -> {
            final Location at = invocation.getArgument(0);
            final double radius = invocation.getArgument(1);
            return players.stream()
                    .filter(player -> player.getLocation().distanceSquared(at) <= radius * radius)
                    .toList();
        });

        final Wearer bare = mock(Wearer.class);
        when(models.wearer(any(Entity.class)))
                .thenAnswer(invocation -> modelled.contains(invocation.<Entity>getArgument(0)) ? wearer : bare);
        when(models.wear(any(Entity.class), anyString())).thenAnswer(invocation -> {
            modelled.add(invocation.getArgument(0));
            return model;
        });
        when(wearer.getModels()).thenReturn(List.of(model));
        when(model.getAnimations()).thenReturn(animations);

        when(mobs.spawn(eq("settler"), any(Location.class), anyInt())).thenAnswer(invocation -> {
            final GolemMob mob = new GolemMob(newBody(), invocation.getArgument(1));
            golem.put(body, mob);
            return Optional.of(mob.getMob());
        });
        when(mobs.find(any(Entity.class)))
                .thenAnswer(invocation -> Optional.ofNullable(golem.get(invocation.<Entity>getArgument(0))).map(GolemMob::getMob));
    }

    /** Matches a request to play {@code name}, however it blends. */
    static Play clip(String name) {
        return argThat(play -> play != null && play.getAnimation().equals(name));
    }

    LongSupplier clock() {
        return () -> now;
    }

    void advance(long millis) {
        now += millis;
    }

    Location at(double x, double y, double z) {
        return new Location(world, x, y, z);
    }

    /** Where every body stands. */
    Location position() {
        return position.clone();
    }

    void moveBodyTo(Location location) {
        position = location.clone();
    }

    /** Lets Golem look at the moves of {@code npc} and do the one whose turn it is, {@code times} times. */
    void tick(SettlerNPC npc, int times) {
        final GolemMob mob = golem.get(npc.getEntity());
        for (int i = 0; i < times; i++) {
            mob.tick();
        }
    }

    /** Runs what the body of {@code npc} does every second. */
    void second(SettlerNPC npc) {
        golem.get(npc.getEntity()).second();
    }

    /** Ends the mob that {@code body} was, as Golem does in the tick after an entity left its world. */
    void end(Entity body) {
        golem.remove(body).end();
    }

    private Mob newBody() {
        final Mob created = mock(Mob.class);
        final Pathfinder createdPathfinder = mock(Pathfinder.class);
        when(created.getPathfinder()).thenReturn(createdPathfinder);
        when(created.getWorld()).thenReturn(world);
        when(created.getLocation()).thenAnswer(invocation -> position.clone());
        when(created.getEyeLocation()).thenAnswer(invocation -> position.clone().add(0, 1.8, 0));
        when(created.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(created.getUniqueId()).thenReturn(UUID.randomUUID());
        when(created.getAttribute(any())).thenReturn(mock(AttributeInstance.class));
        when(created.isValid()).thenReturn(true);
        body = created;
        pathfinder = createdPathfinder;
        return created;
    }

    Player player(Location location) {
        final Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getLocation()).thenAnswer(invocation -> location.clone());
        when(player.getEyeLocation()).thenAnswer(invocation -> location.clone().add(0, 1.62, 0));
        when(player.getWorld()).thenReturn(world);
        players.add(player);
        return player;
    }

    /** A player who always stands on the body, so it counts as watched. */
    Player watcher() {
        final Player player = player(position);
        when(player.getLocation()).thenAnswer(invocation -> position.clone());
        return player;
    }

    void leave(Player player) {
        players.remove(player);
    }

    private static SceneObjectRegistry registry(Models models) {
        try (MockedStatic<PacketEvents> ignored = mockStatic(PacketEvents.class, RETURNS_DEEP_STUBS)) {
            final Constructor<SceneObjectRegistry> constructor = SceneObjectRegistry.class.getDeclaredConstructor(Core.class, Models.class);
            constructor.setAccessible(true);
            return constructor.newInstance(mock(Core.class), models);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Override
    public void close() {
        bukkit.close();
    }
}
