package me.mykindos.betterpvp.buildserver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

@UtilityClass
class Folders {

    /** Makes a folder's files the same as another's, copying only what differs. Answers the files that did. */
    static Set<Path> mirror(Path from, Path to) throws IOException {
        final Set<Path> changed = new HashSet<>();
        Files.createDirectories(to);
        for (Path file : files(from)) {
            final Path copy = to.resolve(from.relativize(file));
            if (!same(file, copy)) {
                Files.createDirectories(copy.getParent());
                Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                changed.add(from.relativize(file));
            }
        }
        for (Path copy : files(to)) {
            if (!Files.exists(from.resolve(to.relativize(copy)))) {
                Files.delete(copy);
                changed.add(to.relativize(copy));
            }
        }
        return changed;
    }

    static void delete(Path folder) throws IOException {
        if (Files.exists(folder)) {
            try (Stream<Path> paths = Files.walk(folder)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }

    private static List<Path> files(Path folder) throws IOException {
        try (Stream<Path> paths = Files.walk(folder)) {
            return paths.filter(Files::isRegularFile).toList();
        }
    }

    private static boolean same(Path file, Path copy) throws IOException {
        return Files.exists(copy)
                && Files.size(file) == Files.size(copy)
                && (Files.getLastModifiedTime(file).equals(Files.getLastModifiedTime(copy)) || Files.mismatch(file, copy) == -1);
    }
}
