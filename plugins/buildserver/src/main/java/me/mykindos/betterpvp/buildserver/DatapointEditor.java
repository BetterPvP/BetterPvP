package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.Mapper;
import dev.brauw.mapper.region.Region;
import dev.brauw.mapper.session.EditSession;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.DatapointChanged;
import me.mykindos.betterpvp.buildmod.protocol.DatapointRemoved;
import me.mykindos.betterpvp.buildmod.protocol.Datapoints;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.Messenger;
import org.jetbrains.annotations.Nullable;

/**
 * Changes the datapoints of builds for the mod, and shows everyone there what changed. The file that Mapper saves is read
 * and written each time, so what someone saves with Mapper's own commands counts as well. Runs on the main thread.
 */
@Singleton
class DatapointEditor {

    private final BuildServerPlugin plugin;
    private final DatapointCatalog catalog;
    private final DatapointChecks checks;
    private final AssetNames assets;
    private final LivePlaces live;
    private final PlacedModels models;
    private final PropModels props;

    @Inject
    DatapointEditor(BuildServerPlugin plugin, DatapointCatalog catalog, DatapointChecks checks, AssetNames assets, LivePlaces live,
                    PlacedModels models, PropModels props) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.checks = checks;
        this.assets = assets;
        this.live = live;
        this.models = models;
        this.props = props;
    }

    /** Sends every datapoint of the build the player is in, if they are in one. */
    void show(Player player) {
        if (BuildNames.of(player.getWorld()).isPresent()) {
            assets.refresh();
            show(player.getWorld(), List.of(player));
        }
    }

    /** Sends every datapoint to the builders in a world, if it is a build. */
    void showAll(World world) {
        show(world, world.getPlayers().stream().filter(Builders::isBuilder).toList());
    }

    private void show(World world, List<Player> players) {
        BuildNames.of(world).ifPresent(build -> {
            final List<Datapoint> saved = read(world).orElse(List.of()).stream().map(this::toMessage).toList();
            props.show(world, saved);
            final List<Datapoint> all = Stream.concat(saved.stream(), models.in(world).stream()).toList();
            players.forEach(player -> send(player, new Datapoints(true, neededIn(build), all)));
        });
    }

    /** The types that the places this build is live as can't do without. */
    private List<String> neededIn(String build) {
        return live.getPlaces().stream().filter(place -> live.buildOf(place).filter(build::equals).isPresent())
                .flatMap(place -> place.getDatapoints().stream()).distinct()
                .flatMap(name -> catalog.getTypes().stream().filter(type -> type.matches(Shape.PERSPECTIVE, name, Set.of())))
                .map(DatapointType::getId).toList();
    }

    private void send(Player player, Datapoints message) {
        final List<Datapoint> all = message.getDatapoints();
        if (BuildModCodec.encode(message).length <= Messenger.MAX_MESSAGE_SIZE) {
            ModMessages.send(plugin, player, message);
            return;
        }
        if (all.size() == 1) {
            // The mod can't make one this large, but Mapper can
            plugin.getSLF4JLogger().warn("The datapoint {} is too large for the mod", all.getFirst().getId());
            ModMessages.send(plugin, player, new Datapoints(message.isFirst(), message.getNeeded(), List.of()));
            return;
        }
        send(player, new Datapoints(message.isFirst(), message.getNeeded(), all.subList(0, all.size() / 2)));
        send(player, new Datapoints(false, message.getNeeded(), all.subList(all.size() / 2, all.size())));
    }

    void put(Player player, PutDatapoint request) {
        final World world = player.getWorld();
        if (BuildNames.of(world).isEmpty() || !checks.isReadable(request.getDatapoint())) {
            return;
        }
        final DatapointType type = catalog.find(request.getDatapoint().getType()).orElse(null);
        final Datapoint wanted = SavedDatapoints.tidy(request.getDatapoint(), type);
        if (PlacedModels.TYPE.equals(type)) {
            final Optional<DatapointChecks.Problem> problem = models.put(world, wanted);
            answer(player, request, problem.map(DatapointChecks.Problem::getProperty).orElse(null), problem.map(DatapointChecks.Problem::getMessage).orElse(null));
            return;
        }
        final Optional<List<Region>> saved = read(world);
        if (saved.isEmpty()) {
            answer(player, request, null, DatapointChecks.message("failed"));
            return;
        }
        final List<Region> all = saved.get();
        final Region old = all.stream().filter(datapoint -> datapoint.getId().toString().equals(wanted.getId())).findAny().orElse(null);
        if (old == null && wanted.getId() != null) {
            answer(player, request, null, DatapointChecks.message("gone"));
            return;
        }
        final List<Region> others = all.stream().filter(datapoint -> datapoint != old).toList();
        final Optional<DatapointChecks.Problem> problem = checks.find(wanted, old, others);
        if (problem.isPresent()) {
            answer(player, request, problem.get().getProperty(), problem.get().getMessage());
            return;
        }
        final Region changed = SavedDatapoints.write(wanted, type, old, old == null ? null : catalog.of(old).orElse(null), world);
        final Datapoint message = toMessage(changed);
        // The game goes by names and tags, so with those of a type it is one
        if (message.getType() != null && !message.getType().equals(wanted.getType())) {
            answer(player, request, null, DatapointChecks.message("other-type", catalog.find(message.getType()).orElseThrow().getName()));
            return;
        }
        if (old == null) {
            all.add(changed);
        } else {
            all.set(all.indexOf(old), changed);
        }
        if (!write(world, all)) {
            answer(player, request, null, DatapointChecks.message("failed"));
            return;
        }
        inMapper(world, session -> {
            session.getRegions().stream().filter(datapoint -> datapoint.getId().equals(changed.getId())).findAny()
                    .ifPresentOrElse(datapoint -> session.replaceRegion(datapoint, changed), () -> session.addRegion(changed));
        });
        answer(player, request, null, null);
        ModMessages.sendAll(plugin, world, new DatapointChanged(message));
    }

    void remove(Player player, String id) {
        final World world = player.getWorld();
        if (BuildNames.of(world).isEmpty() || models.remove(world, id)) {
            return;
        }
        final List<Region> all = read(world).orElse(null);
        if (all != null && !all.removeIf(datapoint -> datapoint.getId().toString().equals(id))) {
            return;
        }
        if (all == null || !write(world, all)) {
            player.sendMessage(DatapointChecks.message("delete-failed").color(NamedTextColor.RED));
        } else {
            tellRemoved(world, id);
        }
    }

    private void tellRemoved(World world, String id) {
        inMapper(world, session -> List.copyOf(session.getRegions()).stream()
                .filter(datapoint -> datapoint.getId().toString().equals(id)).forEach(session::removeRegion));
        ModMessages.sendAll(plugin, world, new DatapointRemoved(id));
    }

    /** Places the model of a prop that does nothing else in its stead, or of all of those when there is no id. */
    void turnIntoModels(Player player, @Nullable String id) {
        final World world = player.getWorld();
        if (BuildNames.of(world).isEmpty()) {
            return;
        }
        final List<Region> others = read(world).orElse(List.of());
        final Map<String, Datapoint> turned = new LinkedHashMap<>();
        Component problem = DatapointChecks.message("turned", "0");
        for (Region region : List.copyOf(others)) {
            final Datapoint prop = SavedDatapoints.tidy(toMessage(region), catalog.of(region).orElse(null));
            if (prop.canBecomeModel() && (id == null || id.equals(prop.getId()))) {
                final Datapoint model = PropModels.modelOf(prop);
                final Optional<DatapointChecks.Problem> wrong = models.check(model);
                if (wrong.isPresent()) {
                    problem = wrong.get().getMessage();
                } else {
                    turned.put(prop.getId(), model);
                    others.remove(region);
                }
            }
        }
        if (turned.isEmpty() || !write(world, others)) {
            player.sendMessage((turned.isEmpty() ? problem : DatapointChecks.message("failed")).color(NamedTextColor.RED));
            return;
        }
        turned.forEach((prop, model) -> {
            final Location at = PlacedModels.placeOf(world, model);
            // A marker is only kept in a chunk that is loaded
            world.getChunkAt(at);
            PlacedModels.placedOf(model).place(at);
            tellRemoved(world, prop);
        });
        // The props are gone from their file by now
        world.save();
        player.sendMessage(DatapointChecks.message("turned", String.valueOf(turned.size())).color(NamedTextColor.GREEN));
    }

    /** One of the datapoints or models of a build. */
    Optional<Datapoint> find(World world, String id) {
        return BuildNames.of(world).flatMap(build -> read(world)).stream().flatMap(List::stream)
                .filter(datapoint -> datapoint.getId().toString().equals(id)).findAny().map(this::toMessage)
                .or(() -> models.find(world, id));
    }

    private Datapoint toMessage(Region region) {
        return SavedDatapoints.read(region, catalog.of(region).orElse(null));
    }

    private void answer(Player player, PutDatapoint request, @Nullable String property, @Nullable Component problem) {
        ModMessages.send(plugin, player, new DatapointAnswer(request.getRequest(), problem == null ? null : BuildTranslations.plain(player, problem), property));
    }

    /** Someone who edits with Mapper saves the list it holds, so that has to change too. */
    private static void inMapper(World world, Consumer<EditSession> change) {
        if (Mapper.isInitialized()) {
            Mapper.get().getSessionManager().getSessions().stream().filter(session -> session.getWorld().equals(world)).forEach(change);
        }
    }

    /** Empty when the file is broken. */
    private Optional<List<Region>> read(World world) {
        try {
            return Optional.of(new ArrayList<>(MapperFiles.readableDatapoints(world)));
        } catch (IOException | RuntimeException e) {
            plugin.getSLF4JLogger().error("Could not read the datapoints of {}", world.getKey(), e);
            return Optional.empty();
        }
    }

    private boolean write(World world, List<Region> datapoints) {
        try {
            MapperFiles.write(world, datapoints);
            props.show(world, datapoints.stream().map(this::toMessage).toList());
            return true;
        } catch (IOException e) {
            plugin.getSLF4JLogger().error("Could not save the datapoints of {}", world.getKey(), e);
            return false;
        }
    }
}
