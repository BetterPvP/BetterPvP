package me.mykindos.betterpvp.buildserver;

import dev.brauw.mapper.Mapper;
import dev.brauw.mapper.region.Region;
import dev.brauw.mapper.session.EditSession;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.DatapointChanged;
import me.mykindos.betterpvp.buildmod.protocol.DatapointRemoved;
import me.mykindos.betterpvp.buildmod.protocol.Datapoints;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.bukkit.entity.Player;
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

    @Inject
    DatapointEditor(BuildServerPlugin plugin, DatapointCatalog catalog, DatapointChecks checks) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.checks = checks;
    }

    /** Sends every datapoint of the build the player is in, if they are in one. */
    void show(Player player) {
        final World world = player.getWorld();
        if (BuildNames.of(world).isEmpty()) {
            return;
        }
        final List<Datapoint> all = read(world).orElse(List.of()).stream().map(this::toMessage).toList();
        for (int from = 0; from == 0 || from < all.size(); from += Datapoints.MOST) {
            ModMessages.send(plugin, player, new Datapoints(from == 0, all.subList(from, Math.min(all.size(), from + Datapoints.MOST))));
        }
    }

    void put(Player player, PutDatapoint request) {
        final World world = player.getWorld();
        final Datapoint wanted = request.getDatapoint();
        if (BuildNames.of(world).isEmpty() || !checks.isReadable(wanted)) {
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
        final Region changed = SavedDatapoints.write(wanted, catalog.find(wanted.getType()).orElse(null), old, world);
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
        tell(world, new DatapointChanged(message));
    }

    void remove(Player player, String id) {
        final World world = player.getWorld();
        if (BuildNames.of(world).isEmpty()) {
            return;
        }
        final List<Region> all = read(world).orElse(List.of());
        if (all.removeIf(datapoint -> datapoint.getId().toString().equals(id)) && write(world, all)) {
            inMapper(world, session -> List.copyOf(session.getRegions()).stream()
                    .filter(datapoint -> datapoint.getId().toString().equals(id)).forEach(session::removeRegion));
            tell(world, new DatapointRemoved(id));
        }
    }

    private Datapoint toMessage(Region region) {
        return SavedDatapoints.read(region, catalog.of(region).orElse(null));
    }

    private void answer(Player player, PutDatapoint request, @Nullable String property, @Nullable Component problem) {
        ModMessages.send(plugin, player, new DatapointAnswer(request.getRequest(), problem == null ? null : BuildTranslations.plain(player, problem), property));
    }

    private void tell(World world, Object message) {
        world.getPlayers().stream().filter(Builders::isBuilder).forEach(player -> ModMessages.send(plugin, player, message));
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
            return true;
        } catch (IOException e) {
            plugin.getSLF4JLogger().error("Could not save the datapoints of {}", world.getKey(), e);
            return false;
        }
    }
}
