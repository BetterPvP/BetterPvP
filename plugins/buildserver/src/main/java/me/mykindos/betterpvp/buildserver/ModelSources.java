package me.mykindos.betterpvp.buildserver;

import com.google.gson.Gson;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import me.mykindos.betterpvp.buildmod.protocol.MissingModel;

/**
 * Where game servers and players get the models that are placed. A server loads them by the group they are published in, so
 * whatever goes live has a file with the groups it needs beside it.
 */
@Singleton
class ModelSources {

    /** The file of a world. The one of a structure starts with its name and a dot. The scripts of the server image read both. */
    static final String FILE = "placed-models.json";

    private final AssetNames assets;
    private final PackModels pack;

    @Inject
    ModelSources(AssetNames assets, PackModels pack) {
        this.assets = assets;
        this.pack = pack;
    }

    /** Those among some models that players wouldn't see. */
    CompletableFuture<List<MissingModel>> missing(Set<String> models) {
        return models.isEmpty() ? CompletableFuture.completedFuture(List.of()) : assets.refresh().thenCombine(pack.read(), (done, inPack) -> {
            final Map<String, String> groups = assets.getGroups();
            return models.stream().flatMap(model -> reason(model, groups, inPack).map(reason -> new MissingModel(model, reason)).stream()).toList();
        });
    }

    private static Optional<String> reason(String model, Map<String, String> groups, Optional<Set<String>> inPack) {
        if (!groups.containsKey(model)) {
            return Optional.of(MissingModel.UNPUBLISHED);
        }
        return inPack.filter(names -> !names.contains(model)).map(names -> MissingModel.NOT_IN_PACK);
    }

    /** Writes the groups of some models, none of which is {@link #missing}. The file is there without models too, so it replaces an older one. */
    void write(Set<String> models, Path file) throws IOException {
        Files.writeString(file, new Gson().toJson(models.stream().map(assets.getGroups()::get).distinct().sorted().toList()));
    }
}
