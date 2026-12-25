package me.mykindos.betterpvp.core.scene.mob;

import java.util.Arrays;
import me.mykindos.betterpvp.core.models.Models;
import dev.brauw.golem.format.Animation;
import dev.brauw.golem.api.Wearer;
import dev.brauw.golem.api.ShownModel;
import dev.brauw.golem.api.PlayingAnimation;
import dev.brauw.golem.api.Play;
import dev.brauw.golem.api.Animations;
import me.mykindos.betterpvp.core.Core;
import com.destroystokyo.paper.entity.Pathfinder;
import com.destroystokyo.paper.entity.ai.MobGoals;
import com.github.retrooper.packetevents.PacketEvents;
import me.mykindos.betterpvp.core.scene.SceneObjectFactory;
import me.mykindos.betterpvp.core.scene.SceneObjectRegistry;
import me.mykindos.betterpvp.core.scene.mob.animation.AnimationProvider;
import me.mykindos.betterpvp.core.scene.mob.animation.MobAnimation;
import me.mykindos.betterpvp.core.scene.mob.sound.MobSound;
import me.mykindos.betterpvp.core.scene.mob.sound.SoundProvider;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.util.BoundingBox;
import org.mockito.MockedStatic;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * A {@link SceneMob} on a mocked body, world, pathfinder and Golem model. Bodies stand at a shared, movable
 * position. Close it after each test to release the static mocks.
 */
public final class MobFixture implements AutoCloseable {

    public final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    public final MobGoals goals = mock(MobGoals.class);
    public final World world = mock(World.class);
    public final World otherWorld = mock(World.class);
    public final Models models = mock(Models.class);
    public final Wearer wearer = mock(Wearer.class);
    public final ShownModel model = mock(ShownModel.class);
    public final Animations animations = mock(Animations.class);
    public final List<Mob> bodies = new ArrayList<>();
    public final List<Player> players = new ArrayList<>();
    public final Map<UUID, Entity> entities = new HashMap<>();

    private final Map<Entity, Location> locations = new HashMap<>();
    private final Set<Entity> modelled = new HashSet<>();
    private Location position;
    private long now = 1_000_000L;

    public Mob body;
    public Pathfinder pathfinder;

    public MobFixture() {
        position = new Location(world, 0.5, 64, 0.5);
        bukkit.when(Bukkit::getMobGoals).thenReturn(goals);
        bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenAnswer(invocation -> players.stream()
                .filter(player -> player.getUniqueId().equals(invocation.getArgument(0)))
                .findFirst().orElse(null));
        bukkit.when(() -> Bukkit.getEntity(any(UUID.class))).thenAnswer(invocation -> entities.get(invocation.<UUID>getArgument(0)));

        stubNearbyPlayers(world);
        stubNearbyPlayers(otherWorld);

        final Wearer bare = mock(Wearer.class);
        when(models.wearer(any(Entity.class)))
                .thenAnswer(invocation -> modelled.contains(invocation.<Entity>getArgument(0)) ? wearer : bare);
        when(models.wear(any(Entity.class), anyString())).thenAnswer(invocation -> {
            modelled.add(invocation.getArgument(0));
            return model;
        });
        when(wearer.getModels()).thenReturn(List.of(model));
        when(model.getAnimations()).thenReturn(animations);
    }

    private void stubNearbyPlayers(World inWorld) {
        when(inWorld.getNearbyPlayers(any(Location.class), anyDouble())).thenAnswer(invocation -> {
            final Location at = invocation.getArgument(0);
            final double radius = invocation.getArgument(1);
            return players.stream()
                    .filter(player -> player.isOnline() && player.getWorld() == at.getWorld())
                    .filter(player -> player.getLocation().distanceSquared(at) <= radius * radius)
                    .toList();
        });
    }

    /** Matches a request to play {@code name}, however it blends. */
    public static Play clip(String name) {
        return argThat(play -> play != null && play.getAnimation().equals(name));
    }

    /** Makes the model play exactly these clips. */
    public void nowPlaying(String... clips) {
        final List<PlayingAnimation> playing = Arrays.stream(clips).map(name -> {
            final PlayingAnimation clip = mock(PlayingAnimation.class);
            final Animation animation = mock(Animation.class);
            when(animation.getName()).thenReturn(name);
            when(clip.getAnimation()).thenReturn(animation);
            return clip;
        }).toList();
        when(animations.playing()).thenReturn(playing);
    }

    /** A clock tests move by hand. */
    public LongSupplier clock() {
        return () -> now;
    }

    public void advance(long millis) {
        now += millis;
    }

    public Location at(double x, double y, double z) {
        return new Location(world, x, y, z);
    }

    /** Where every body stands. */
    public Location position() {
        return position.clone();
    }

    public void moveBodyTo(Location location) {
        position = location.clone();
    }

    public Mob newBody() {
        final Mob created = mock(Mob.class);
        final Pathfinder createdPathfinder = mock(Pathfinder.class);
        final UUID uuid = UUID.randomUUID();
        when(created.getPathfinder()).thenReturn(createdPathfinder);
        when(created.getWorld()).thenAnswer(invocation -> position.getWorld());
        when(created.getLocation()).thenAnswer(invocation -> position.clone());
        when(created.getEyeLocation()).thenAnswer(invocation -> position.clone().add(0, 1.8, 0));
        when(created.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(created.getUniqueId()).thenReturn(uuid);
        when(created.getEntityId()).thenReturn(42);
        when(created.isValid()).thenReturn(true);
        when(created.getBoundingBox()).thenAnswer(invocation -> box(position));
        bodies.add(created);
        body = created;
        pathfinder = createdPathfinder;
        return created;
    }

    /** A box 0.6 wide and 2 tall standing on {@code feet}. */
    public static BoundingBox box(Location feet) {
        return new BoundingBox(feet.getX() - 0.3, feet.getY(), feet.getZ() - 0.3,
                feet.getX() + 0.3, feet.getY() + 2, feet.getZ() + 0.3);
    }

    /** An online player standing at {@code location}, who can be moved with {@link #move}. */
    public Player player(Location location) {
        final Player player = mock(Player.class);
        final UUID uuid = UUID.randomUUID();
        locations.put(player, location.clone());
        when(player.getUniqueId()).thenReturn(uuid);
        when(player.getLocation()).thenAnswer(invocation -> locations.get(player).clone());
        when(player.getEyeLocation()).thenAnswer(invocation -> locations.get(player).clone().add(0, 1.62, 0));
        when(player.getWorld()).thenAnswer(invocation -> locations.get(player).getWorld());
        when(player.getBoundingBox()).thenAnswer(invocation -> box(locations.get(player)));
        when(player.isOnline()).thenReturn(true);
        when(player.isValid()).thenReturn(true);
        players.add(player);
        entities.put(uuid, player);
        return player;
    }

    /** A player who always stands on the body, so the mob counts as watched. */
    public Player watcher() {
        final Player player = player(position);
        when(player.getLocation()).thenAnswer(invocation -> position.clone());
        when(player.getWorld()).thenAnswer(invocation -> position.getWorld());
        return player;
    }

    /** A living entity at {@code location} that can be moved with {@link #move}. */
    public LivingEntity living(Location location) {
        final LivingEntity living = mock(LivingEntity.class);
        final UUID uuid = UUID.randomUUID();
        locations.put(living, location.clone());
        when(living.getUniqueId()).thenReturn(uuid);
        when(living.getLocation()).thenAnswer(invocation -> locations.get(living).clone());
        when(living.getEyeLocation()).thenAnswer(invocation -> locations.get(living).clone().add(0, 1.5, 0));
        when(living.getWorld()).thenAnswer(invocation -> locations.get(living).getWorld());
        when(living.getBoundingBox()).thenAnswer(invocation -> box(locations.get(living)));
        when(living.isValid()).thenReturn(true);
        entities.put(uuid, living);
        return living;
    }

    public void move(Entity entity, Location location) {
        locations.put(entity, location.clone());
    }

    /** A mob with no model, set up and initialized on a fresh body. */
    public TestMob spawn(Consumer<TestMob> components) {
        return spawn(null, components);
    }

    /** A mob initialized on a fresh body, bound to {@code modelId} when it isn't null. */
    public TestMob spawn(String modelId, Consumer<TestMob> components) {
        final TestMob mob = create(modelId, components);
        mob.init(newBody());
        return mob;
    }

    /** A chunk-managed mob anchored at the body position and materialized once. */
    public TestMob spawnChunkManaged(String modelId, Consumer<TestMob> components) {
        final TestMob mob = create(modelId, components);
        mob.configureMaterialization(position(), anchor -> newBody());
        mob.materialize();
        return mob;
    }

    public TestMob create(String modelId, Consumer<TestMob> components) {
        final TestMob mob = new TestMob(factory(), components, clock());
        mob.setModelId(modelId);
        return mob;
    }

    /** A factory whose objects wear the fixture's model. */
    public SceneObjectFactory factory() {
        final SceneObjectFactory factory = mock(SceneObjectFactory.class);
        when(factory.getModels()).thenReturn(models);
        return factory;
    }

    /** A real scene registry, built with PacketEvents stubbed out. */
    public static SceneObjectRegistry registry(Models models) {
        try (MockedStatic<PacketEvents> ignored = mockStatic(PacketEvents.class, RETURNS_DEEP_STUBS)) {
            final Constructor<SceneObjectRegistry> constructor = SceneObjectRegistry.class.getDeclaredConstructor(Core.class, Models.class);
            constructor.setAccessible(true);
            return constructor.newInstance(mock(Core.class), models);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** Ticks {@code mob} {@code times} times. */
    public static void tick(SceneMob mob, int times) {
        for (int i = 0; i < times; i++) {
            mob.tick();
        }
    }

    @Override
    public void close() {
        bukkit.close();
    }

    /** A mob whose components are supplied by the test, on the fixture's clock. */
    public static final class TestMob extends SceneMob {

        private final Consumer<TestMob> components;
        public int registrations;

        public TestMob(SceneObjectFactory factory, Consumer<TestMob> components, LongSupplier clock) {
            super(factory, EntityType.ZOMBIE, Disposition.HOSTILE, clock);
            this.components = components;
        }

        @Override
        protected void registerComponents() {
            registrations++;
            components.accept(this);
        }

        public void sound(MobSound sound, SoundProvider provider) {
            setSound(sound, provider);
        }

        public void clip(MobAnimation animation, AnimationProvider provider) {
            setAnimation(animation, provider);
        }
    }
}
