package me.mykindos.betterpvp.clans.world.ship;

import dev.brauw.golem.api.ShownModel;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.clans.Clans;
import me.mykindos.betterpvp.clans.scene.ClansSceneObjectFactory;
import me.mykindos.betterpvp.core.world.content.SceneSpawn;
import me.mykindos.betterpvp.core.world.content.WorldContent;
import me.mykindos.betterpvp.core.world.content.WorldContentBinding;
import me.mykindos.betterpvp.core.world.content.WorldContentService;
import me.mykindos.betterpvp.core.world.content.WorldSelector;
import me.mykindos.betterpvp.core.Core;
import me.mykindos.betterpvp.core.scene.behavior.SceneBehavior;
import me.mykindos.betterpvp.core.scene.behavior.TagAnchor;
import me.mykindos.betterpvp.core.scene.behavior.ViewerTagBehavior;
import me.mykindos.betterpvp.core.scene.prop.InteractiveProp;
import me.mykindos.betterpvp.core.world.datapoint.RegionIndex;
import me.mykindos.betterpvp.core.world.datapoint.RegionTags;
import me.mykindos.betterpvp.core.world.site.crew.CrewService;
import me.mykindos.betterpvp.datapoints.PointRegion;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The wheel of a moored ship: the thing a captain clicks to leave.
 * <p>
 * A helm is one {@code ship_helm} marker authored inside the vessel's {@code .structure}, and it needs no tags at all.
 * The point of the data-point is that being a helm <em>is</em> the configuration — where a prop has to be told that it
 * is clickable and what its click opens, a helm is only ever one thing, and a vessel authored without the right pair of
 * tags is a ship nobody can sail.
 * <p>
 * Which mooring it belongs to comes from the {@code berth:} tag {@link ShipService} stamps on everything a paste
 * places, so two hulls in one world — byte-identical copies of the same structure — each answer for their own crew.
 *
 * <h3>Data point</h3>
 * {@code ship_helm} (perspective, authored inside the structure). No tags: the wheel wears its own model, and the
 * marker's facing is which way it is mounted.
 */
@CustomLog
@Singleton
public class ShipHelms implements WorldContent {

    static final String HELM_POINT = "ship_helm";

    /** The wheel a player sees and clicks. Mounted on the wall the marker faces, so its facing comes off the marker. */
    private static final String HELM_MODEL = "pirate_helm_floor";
    private static final float HELM_SCALE = 1.5f;

    private static final Component PROMPT = Component.translatable("clans.ship.helm-prompt").color(NamedTextColor.AQUA);
    private static final Color GLOW = Color.fromRGB(0xFFE493);

    private final ClansSceneObjectFactory objectFactory;
    private final ShipInteractions interactions;
    private final CrewService crewService;
    private final Core core;
    private final WorldContentService contentService;
    private final Clans clans;

    /**
     * The helms that currently have a body, by {@link BerthKey}. Anything that wants to animate a wheel or bolt
     * something to it needs the live prop, and a marker on a map is not one.
     */
    private final Map<String, InteractiveProp> live = new ConcurrentHashMap<>();

    @Inject
    ShipHelms(@NotNull ClansSceneObjectFactory objectFactory, @NotNull ShipInteractions interactions,
              @NotNull CrewService crewService, @NotNull Core core,
              @NotNull WorldContentService contentService, @NotNull Clans clans) {
        this.objectFactory = objectFactory;
        this.interactions = interactions;
        this.crewService = crewService;
        this.core = core;
        this.contentService = contentService;
        this.clans = clans;
    }

    /**
     * Adds the helms to every world's content. Any world, because a vessel's structure is moored wherever a dock asks
     * for it, including in cloned island instances.
     */
    public void register() {
        contentService.register(clans, new WorldContentBinding(WorldSelector.any(), () -> List.of(this))
                .withRequiresModels(true));
    }

    /** The live wheel at one mooring, or empty if its chunk is unloaded or the vessel has no helm. */
    public @NotNull Optional<InteractiveProp> helm(@NotNull String worldName, @NotNull String berthId) {
        return Optional.ofNullable(live.get(key(worldName, berthId)));
    }

    @Override
    public @NotNull List<SceneSpawn> sceneObjects(@NotNull World world, @NotNull RegionIndex regions) {
        final List<PointRegion> markers = regions.find(HELM_POINT, PointRegion.class);
        if (markers.isEmpty()) {
            return List.of();
        }

        log.info("Helms in '{}': {} marker(s)", world.getName(), markers.size()).submit();

        final List<SceneSpawn> helms = new ArrayList<>(markers.size());
        for (PointRegion marker : markers) {
            helms.add(helm(marker));
        }
        return helms;
    }

    /**
     * Assembles one helm: an invisible hotspot on the wheel the builder made out of blocks, plus the prompt that says
     * what it is for. Both are attached in a decorator, so they come back every time the prop re-materializes after its
     * chunk cycles.
     */
    private @NotNull SceneSpawn helm(@NotNull PointRegion marker) {
        final String berthId = RegionTags.of(marker).getString(ShipService.BERTH_TAG, "");
        final Location home = marker.getLocation();

        final InteractiveProp prop = new InteractiveProp(objectFactory);
        prop.addDecorator(object -> {
            final InteractiveProp self = (InteractiveProp) object;
            self.setInteractionHandler(interactions::takeTheWheel);
            final ShownModel wheel = self.wear(HELM_MODEL);
            wheel.setSize(HELM_SCALE);
            self.addBehavior(new HelmRegistration(key(home.getWorld().getName(), berthId), self));

            // Measured off the model rather than off the backing entity, which keeps its own dimensions however large
            // the wheel is drawn - so the prompt clears the helm instead of sitting inside it.
            self.addBehavior(new ViewerTagBehavior(core, TagAnchor.above(self, wheel.getModel().getHitbox().getHeight() * HELM_SCALE + 0.2), new Vector(),
                    viewer -> awaitingDeparture(viewer, berthId) ? PROMPT : null,
                    display -> display.setShadowed(true)));
            self.addBehavior(new HelmGlow(wheel, home, berthId));
        });

        return new SceneSpawn(prop, home, objectFactory::backingEntity);
    }

    /**
     * Whether this viewer is the one person the prompt and the glow are for: the captain of the crew gathered on <em>this</em> hull,
     * still in port. Anyone else either cannot set sail or is already under way, and the label would be telling
     * them to do something the wheel would refuse.
     */
    private boolean awaitingDeparture(@NotNull Player viewer, @NotNull String berthId) {
        return crewService.captainedBy(viewer.getUniqueId())
                .filter(crew -> !crew.isSailing())
                .filter(crew -> berthId.isEmpty() || crew.getBerthId().equalsIgnoreCase(berthId))
                .isPresent();
    }

    /** Berth ids are stamped lower-cased, so the lookup key is too — a caller reading one back off a marker matches. */
    private static @NotNull String key(@NotNull String worldName, @NotNull String berthId) {
        return BerthKey.of(worldName, berthId.toLowerCase(Locale.ROOT));
    }

    /** Makes the wheel glow for the captains who can sail with it, and nobody else. */
    @RequiredArgsConstructor
    private class HelmGlow implements SceneBehavior {

        private static final int REFRESH_TICKS = 10;

        private final ShownModel wheel;
        private final Location home;
        private final String berthId;
        private final Set<UUID> captains = new HashSet<>();
        private int countdown;

        @Override
        public void tick() {
            if (--countdown > 0) {
                return;
            }
            countdown = REFRESH_TICKS;
            // The wheel remembers its glow for a player who only changes worlds, and forgets it for one who quits
            captains.removeIf(id -> {
                final Player captain = Bukkit.getPlayer(id);
                if (captain != null && captain.getWorld().equals(home.getWorld())) {
                    return false;
                }
                if (captain != null) {
                    wheel.setGlow(captain, null);
                }
                return true;
            });
            for (Player viewer : home.getWorld().getPlayers()) {
                final boolean captain = awaitingDeparture(viewer, berthId);
                if (captain && captains.add(viewer.getUniqueId())) {
                    wheel.setGlow(viewer, GLOW);
                } else if (!captain && captains.remove(viewer.getUniqueId())) {
                    wheel.setGlow(viewer, null);
                }
            }
        }
    }

    /**
     * Keeps {@link #live} honest. Behaviours are started when the prop materializes and stopped when it goes away, so
     * a wheel whose chunk has cycled out stops answering instead of handing back a prop with no body.
     */
    @RequiredArgsConstructor
    private class HelmRegistration implements SceneBehavior {

        private final String key;
        private final InteractiveProp prop;

        @Override
        public void start() {
            live.put(key, prop);
        }

        @Override
        public void tick() {
        }

        @Override
        public void stop() {
            live.remove(key, prop);
        }
    }
}
