package me.mykindos.betterpvp.core.world.settler.presence;

import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.scene.behavior.AmbientParticleBehavior;
import me.mykindos.betterpvp.core.scene.behavior.BoneTagAnchor;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffectBehavior;
import me.mykindos.betterpvp.core.scene.behavior.ScriptEffects;
import me.mykindos.betterpvp.core.scene.behavior.TagBehavior;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContentScope;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.settler.Roster;
import me.mykindos.betterpvp.core.world.settler.Settler;
import me.mykindos.betterpvp.core.world.settler.SettlerKind;
import me.mykindos.betterpvp.core.world.settler.SettlerLook;
import me.mykindos.betterpvp.core.world.settler.SettlerRarity;
import me.mykindos.betterpvp.core.world.settler.SettlerService;
import me.mykindos.betterpvp.core.world.settler.SettlerSite;
import me.mykindos.betterpvp.core.world.site.SiteInstance;
import me.mykindos.betterpvp.core.world.site.SiteInstances;
import me.mykindos.betterpvp.core.world.site.SiteKey;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Mob;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * A {@link SettlerPresence} on a fake camp site in a mocked world, with the fixture's clock. Bodies are registered as
 * the world's content scope does, but materialize only when a test asks. Close it after each test.
 */
final class SettlerFixture implements AutoCloseable {

    static final String WORLD = "camp_world";
    static final String MODEL = "settler_builder";

    final SettlerWorld fixture = new SettlerWorld();
    final MockedStatic<TagBehavior> tags = mockStatic(TagBehavior.class);
    final MockedStatic<BoneTagAnchor> boneTags = mockStatic(BoneTagAnchor.class);
    final ScriptEffects scriptEffects = mock(ScriptEffects.class, invocation -> mock(ScriptEffectBehavior.class));
    final List<List<?>> particles = new ArrayList<>();
    final MockedConstruction<AmbientParticleBehavior> particleBehaviors = mockConstruction(
            AmbientParticleBehavior.class, (created, context) -> particles.add(context.arguments()));

    final SettlerService service = new SettlerService();
    final SettlerSite site = mock(SettlerSite.class);
    final SiteInstances instances = mock(SiteInstances.class);
    final SettlerFactory factory = new SettlerFactory(fixture.registry, mock(Core.class), fixture.mobs);
    final WorldContentScope scope = mock(WorldContentScope.class);
    final RegionIndex regions = mock(RegionIndex.class);
    final Roster roster = new Roster();
    final SiteKey key = SiteKey.of("camp", 7);
    final List<SceneSpawn> spawns = new ArrayList<>();
    final Map<String, List<Location>> ways = new HashMap<>();
    final SettlerPresence presence;

    SettlerLook look = new SettlerLook(MODEL, null, "idle", "walk", "work", 1.2, List.of());

    SettlerFixture() {
        service.register("camp", site);
        when(site.roster(key)).thenReturn(Optional.of(roster));
        when(site.look(eq(key), any(Settler.class))).thenAnswer(invocation -> look);
        when(site.home(eq(key), any(World.class), any(RegionIndex.class))).thenReturn(Optional.of(fixture.position()));
        when(site.wayToWork(eq(key), any(World.class), any(RegionIndex.class), any(Settler.class), any(Location.class)))
                .thenAnswer(invocation -> ways.getOrDefault(invocation.<Settler>getArgument(3).getAssignment(), List.of()));

        final SiteInstance instance = new SiteInstance(UUID.randomUUID(), key, WORLD, SiteInstance.State.READY);
        when(instances.byWorld(WORLD)).thenReturn(Optional.of(instance));
        when(instances.forKey(key)).thenReturn(List.of(instance));
        when(fixture.world.getName()).thenReturn(WORLD);
        when(fixture.world.getSpawnLocation()).thenReturn(fixture.at(100, 70, 100));
        fixture.bukkit.when(() -> Bukkit.getWorld(WORLD)).thenReturn(fixture.world);
        FakeGround.floorAt(fixture.world, 63);

        doAnswer(invocation -> {
            final SceneSpawn spawn = invocation.getArgument(0);
            spawns.add(spawn);
            fixture.registry.register(spawn.getObject());
            return null;
        }).when(scope).add(any(SceneSpawn.class));
        presence = new SettlerPresence(service, instances, factory, scriptEffects, fixture.clock());
    }

    @Override
    public void close() {
        particleBehaviors.close();
        boneTags.close();
        tags.close();
        fixture.close();
    }

    Settler settler(SettlerRarity rarity, SettlerKind kind, String assignment) {
        final Settler settler = new Settler();
        settler.setId(UUID.randomUUID());
        settler.setName("Aldric Tanner");
        settler.setRarity(rarity);
        settler.setKind(kind);
        settler.setAssignment(assignment);
        roster.getSettlers().add(settler);
        return settler;
    }

    Settler idle() {
        return settler(SettlerRarity.COMMON, SettlerKind.RESIDENT, null);
    }

    Settler working(String workplace, Location at) {
        way(workplace, at);
        return settler(SettlerRarity.COMMON, SettlerKind.WORKER, workplace);
    }

    /** Sets which points a settler passes on its way to {@code workplace}, which is the last of them. */
    void way(String workplace, Location... points) {
        ways.put(workplace, List.of(points));
    }

    void install() {
        presence.content().install(fixture.world, regions, scope);
    }

    void modelInstalled() {
        when(fixture.models.exists(MODEL)).thenReturn(true);
        when(fixture.models.hasClip(any(), anyString())).thenReturn(true);
    }

    /** The latest body given to {@code settler}. */
    SettlerNPC npc(Settler settler) {
        return (SettlerNPC) spawnOf(settler).getObject();
    }

    /** The latest spawn made for {@code settler}. */
    SceneSpawn spawnOf(Settler settler) {
        return spawns.stream()
                .filter(spawn -> ((SettlerNPC) spawn.getObject()).getSettlerId().equals(settler.getId()))
                .reduce((first, second) -> second).orElseThrow();
    }

    /** Spawns the settler's body at its anchor, as a chunk load does. */
    Mob materialize(Settler settler) {
        final SettlerNPC npc = npc(settler);
        npc.configureMaterialization(spawnOf(settler).getAnchor(), spawnOf(settler).getEntityFactory());
        npc.materialize();
        return (Mob) npc.getEntity();
    }
}
