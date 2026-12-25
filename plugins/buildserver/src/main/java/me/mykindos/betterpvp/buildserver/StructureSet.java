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
        return group.isStages() ? titleOf(STAGE.matcher(structure).replaceFirst("")) : group.getName();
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
    }
}
