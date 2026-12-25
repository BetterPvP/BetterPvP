package me.mykindos.betterpvp.buildmod;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import me.mykindos.betterpvp.buildmod.protocol.UploadStatus;

/** The files on their way to the server, one after another. They go on while the screen is closed, until the player leaves. */
final class Outbox {

    private final List<OutgoingFile> files = new ArrayList<>();
    private int lastId;

    /** Forgets the ones that were refused before. */
    void add(List<Path> paths) {
        files.removeIf(file -> file.getProblem() != null);
        paths.forEach(path -> files.add(new OutgoingFile(++lastId, path)));
    }

    void tick() {
        files.stream().filter(file -> file.getProblem() == null).findFirst().ifPresent(file -> {
            if (file.isStarted()) {
                file.tick();
            } else {
                file.start();
            }
        });
    }

    /** Answers whether a file arrived. */
    boolean show(UploadStatus status) {
        files.forEach(file -> file.show(status));
        return files.removeIf(file -> {
            if (file.isDone()) {
                file.close();
            }
            return file.isDone();
        });
    }

    void clear() {
        files.forEach(OutgoingFile::close);
        files.clear();
    }

    /** The ones that wait, are on their way or were refused. */
    List<OutgoingFile> getFiles() {
        return List.copyOf(files);
    }
}
