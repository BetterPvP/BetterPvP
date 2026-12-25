package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import me.mykindos.betterpvp.structure.Schematic;
import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.CompoundBinaryTag;

/** The names of the models that are placed in something or that a datapoint in it names, and of those whose look they take. */
@UtilityClass
class UsedModels {

    private static final Pattern REGION = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");
    /** How datapoints name one, the ones of placed models in a structure too. */
    private static final Pattern TAG = Pattern.compile("\\s*(?:model|skin)\\s*:\\s*(\\S|\\S.*\\S)\\s*", Pattern.CASE_INSENSITIVE);

    /** Those in the folder of a build, wherever they are in it. */
    static Set<String> in(Path build) throws IOException {
        final Set<String> names = MapperFiles.tagsIn(build).flatMap(UsedModels::named).collect(Collectors.toCollection(TreeSet::new));
        final Path entities = build.resolve("entities");
        if (!Files.isDirectory(entities)) {
            return names;
        }
        for (Path file : Folders.files(entities)) {
            final Matcher region = REGION.matcher(file.getFileName().toString());
            if (region.matches()) {
                new RegionFile(Integer.parseInt(region.group(1)), Integer.parseInt(region.group(2)), Integer.MAX_VALUE,
                        (name, mostBytes) -> Files.readAllBytes(entities.resolve(name)))
                        .read(file, chunk -> chunk.getList("Entities").stream().flatMap(UsedModels::of).forEach(names::add));
            }
        }
        return names;
    }

    private static Stream<String> of(BinaryTag entity) {
        final CompoundBinaryTag data = ((CompoundBinaryTag) entity).getCompound("BukkitValues");
        return Stream.of(PlacedModel.MODEL, PlacedModel.SKIN).map(key -> data.getString(key.toString())).filter(name -> !name.isEmpty());
    }

    /** The model in a tag, if it has one. */
    private static Stream<String> named(String tag) {
        final Matcher model = TAG.matcher(tag);
        return model.matches() ? Stream.of(model.group(1)) : Stream.empty();
    }

    static Set<String> in(Schematic structure) {
        return structure.getRegions().stream().flatMap(datapoint -> datapoint.getTags().stream()).flatMap(UsedModels::named)
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
