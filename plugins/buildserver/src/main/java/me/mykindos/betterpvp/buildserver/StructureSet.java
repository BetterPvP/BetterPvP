package me.mykindos.betterpvp.buildserver;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.Value;

/** Structures that are built together in one world. It is a build with the name of the set. */
@Value
class StructureSet {

    private static final Pattern STAGE = Pattern.compile("_\\d+$");

    String name;
    List<Group> groups;

    /** The group whose folder a structure or an asset is in. */
    Optional<Group> groupOf(String structure) {
        final String folder = structure.substring(0, Math.max(0, structure.lastIndexOf('/')));
        return groups.stream().filter(group -> group.getFolder().equals(folder)).findAny();
    }

    /** The title of the row a structure's plot is in. The stages of a building have a row of their own. */
    String rowOf(String structure) {
        final Group group = groupOf(structure).orElseThrow();
        return group.isStages() ? titleOf(assetOf(structure)) : group.getName();
    }

    /** The asset that a structure is published in. The stages of a building share one. */
    String assetOf(String structure) {
        return groupOf(structure).orElseThrow().isStages() ? STAGE.matcher(structure).replaceFirst("") : structure;
    }

    /** What people call a structure, such as Great Hall 1 for {@code camps/great_hall_1}. */
    static String titleOf(String structure) {
        final StringBuilder title = new StringBuilder();
        for (String word : structure.substring(structure.lastIndexOf('/') + 1).split("_")) {
            title.append(title.isEmpty() ? "" : " ").append(word.substring(0, Math.min(1, word.length())).toUpperCase(Locale.ROOT))
                    .append(word.substring(Math.min(1, word.length())));
        }
        return title.toString();
    }

    @Value
    static class Group {

        String name;
        /** The folder of its files among the schematics of a game server. */
        String folder;
        /** Whether the number at the end of a structure's name is its stage. */
        boolean stages;

        /** The structure that people call something. Empty when files can't have that name. A building without a stage gets its first. */
        Optional<String> structureOf(String title) {
            final String name = title.strip().toLowerCase(Locale.ROOT).replaceAll("[ _]+", "_");
            if (!name.matches("[a-z0-9][a-z0-9_]{0,40}")) {
                return Optional.empty();
            }
            return Optional.of(folder + "/" + name + (stages && !STAGE.matcher(name).find() ? "_1" : ""));
        }
    }
}
