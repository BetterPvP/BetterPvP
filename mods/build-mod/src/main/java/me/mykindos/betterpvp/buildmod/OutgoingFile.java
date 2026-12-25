package me.mykindos.betterpvp.buildmod;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import me.mykindos.betterpvp.buildmod.protocol.StartUpload;
import me.mykindos.betterpvp.buildmod.protocol.UploadPart;
import me.mykindos.betterpvp.buildmod.protocol.UploadStatus;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** A file or the folder of a world that waits, is on its way or was refused. */
final class OutgoingFile {

    /** Three megabytes a second, well below where the proxies end the connection. */
    private static final int MOST_PARTS_PER_TICK = 5;

    private final int id;
    private final Path path;
    private @Nullable InputStream in;
    private long size;
    private long sent;
    /** The zip of a folder. */
    private @Nullable CompletableFuture<Path> packing;
    /** The last word of the server. Null until it answered. */
    private @Nullable UploadStatus status;
    private @Nullable Component problem;

    OutgoingFile(int id, Path path) {
        this.id = id;
        this.path = path;
    }

    void start() {
        if (isFolder()) {
            packing = CompletableFuture.supplyAsync(() -> {
                try {
                    return WorldFolder.pack(path);
                } catch (IOException e) {
                    throw new CompletionException(e);
                }
            });
        } else {
            offer(path, getName());
        }
    }

    private void offer(Path file, String name) {
        try {
            size = Files.size(file);
            in = Files.newInputStream(file);
            ClientPlayNetworking.send(BuildPayload.of(new StartUpload(id, name, size)));
        } catch (IOException e) {
            fail("unreadable");
        }
    }

    /** Sends the next parts, as far as the server keeps up. */
    void tick() {
        if (packing != null && in == null && packing.isDone()) {
            packing.whenComplete((zip, error) -> {
                if (error == null) {
                    // The server drops the ending
                    offer(zip, getName() + ".zip");
                } else {
                    fail(error.getCause() instanceof NoSuchFileException ? "no-world" : "unreadable");
                }
            });
        }
        if (in == null || status == null || !UploadStatus.SENDING.equals(status.getState())) {
            return;
        }
        try {
            for (int parts = 0; parts < MOST_PARTS_PER_TICK && sent < size && sent - status.getReceived() < UploadPart.MOST_AHEAD; parts++) {
                final byte[] bytes = in.readNBytes((int) Math.min(UploadPart.MOST_BYTES, size - sent));
                if (bytes.length == 0) {
                    throw new IOException("The file became shorter");
                }
                sent += bytes.length;
                ClientPlayNetworking.send(new UploadPayload(UploadPart.encode(id, bytes)));
            }
        } catch (IOException e) {
            fail("unreadable");
        }
    }

    void show(UploadStatus status) {
        if (status.getId() != id || problem != null) {
            return;
        }
        this.status = status;
        if (UploadStatus.REFUSED.equals(status.getState())) {
            problem = Component.literal(String.valueOf(status.getProblem()));
            close();
        }
    }

    void close() {
        try {
            if (in != null) {
                in.close();
                in = null;
            }
        } catch (IOException e) {
            // It was only read
        }
        if (packing != null) {
            packing.thenAccept(OutgoingFile::delete);
            packing = null;
        }
    }

    private static void delete(Path zip) {
        try {
            Files.deleteIfExists(zip);
        } catch (IOException e) {
            // The system clears its temporary files some day
        }
    }

    private void fail(String reason) {
        problem = Component.translatable("betterpvp-build.uploads." + reason);
        close();
    }

    boolean isStarted() {
        return in != null || packing != null;
    }

    boolean isDone() {
        return status != null && UploadStatus.DONE.equals(status.getState());
    }

    @Nullable Component getProblem() {
        return problem;
    }

    String getName() {
        // A whole drive has no name
        return String.valueOf(path.getFileName() == null ? path : path.getFileName());
    }

    private boolean isFolder() {
        return Files.isDirectory(path);
    }

    /** A guess, to show an icon. */
    boolean isWorld() {
        return isFolder() || getName().toLowerCase(Locale.ROOT).endsWith(".zip");
    }

    Component getProgress() {
        if (status == null) {
            return Component.translatable("betterpvp-build.uploads." + (packing != null && in == null ? "packing" : "waiting"));
        }
        return UploadStatus.SENDING.equals(status.getState())
                ? Component.translatable("betterpvp-build.uploads.sending", status.getReceived() * 100 / size)
                : Component.translatable("betterpvp-build.uploads.checking");
    }
}
