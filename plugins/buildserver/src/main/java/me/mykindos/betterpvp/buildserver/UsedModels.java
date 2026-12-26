package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import me.mykindos.betterpvp.datapoints.DatapointFiles;
import me.mykindos.betterpvp.placedmodel.PlacedModel;
import me.mykindos.betterpvp.structure.Schematic;
import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.CompoundBinaryTag;

/** The names of the models that are placed in something or that a datapoint in it names, and of those whose look they take. */
@UtilityClass
class UsedModels {

    private static final Pattern REGION = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");
    /** The datapoints that the game puts a model up for: props, NPCs and the placed models of a structure. */
    private static final Set<String> SHOWN = Set.of("prop", "npc_resident", PlacedModel.DATAPOINT);
    private static final Pattern MODEL = tag("model");
    private static final Pattern SKIN = tag("skin");

    private static Pattern tag(String key) {
        return Pattern.compile("\\s*" + key + "\\s*:\\s*(\\S|\\S.*\\S)\\s*", Pattern.CASE_INSENSITIVE);
    }

    /** Those in the folder of a build, wherever they are in it. */
    static Set<String> in(Path build) throws IOException {
        final Set<String> names = DatapointFiles.readAll(build).stream()
                .flatMap(datapoint -> named(datapoint.getName(), SavedDatapoints.tagsOf(datapoint))).collect(Collectors.toCollection(TreeSet::new));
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

    private static Stream<String> named(String name, Set<String> tags) {
        final String datapoint = name.strip().toLowerCase(Locale.ROOT);
        if (!SHOWN.contains(datapoint)) {
            return Stream.empty();
        }
        final List<String> models = valuesOf(MODEL, tags);
        // Without a model a prop is invisible, but an NPC has one by default
        return models.isEmpty() && datapoint.equals("prop") ? Stream.empty() : Stream.concat(models.stream(), valuesOf(SKIN, tags).stream());
    }

    private static List<String> valuesOf(Pattern tag, Set<String> tags) {
        return tags.stream().map(tag::matcher).filter(Matcher::matches).map(found -> found.group(1)).toList();
    }

    static Set<String> in(Schematic structure) {
        return structure.getRegions().stream().flatMap(datapoint -> named(datapoint.getName(), datapoint.getTags()))
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
