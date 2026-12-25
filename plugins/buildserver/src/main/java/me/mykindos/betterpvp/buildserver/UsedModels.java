package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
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

/** The names of the models that are placed in something, and of those whose look they take. */
@UtilityClass
class UsedModels {

    private static final Pattern REGION = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");

    /** Those in the folder of a build, wherever they are in it. */
    static Set<String> in(Path build) throws IOException {
        final Set<String> names = new TreeSet<>();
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

    static Set<String> in(Schematic structure) {
        return structure.getRegions().stream().filter(datapoint -> datapoint.getName().equals(PlacedModel.DATAPOINT))
                .flatMap(datapoint -> PlacedModel.ofTags(datapoint.getTags()).stream())
                .flatMap(model -> Stream.of(model.getModel(), model.getSkin())).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
