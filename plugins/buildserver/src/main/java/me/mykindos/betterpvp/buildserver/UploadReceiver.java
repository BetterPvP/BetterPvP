package me.mykindos.betterpvp.buildserver;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import lombok.RequiredArgsConstructor;
import me.mykindos.betterpvp.buildmod.protocol.BuildModCodec;
import me.mykindos.betterpvp.buildmod.protocol.StartUpload;
import me.mykindos.betterpvp.buildmod.protocol.UploadPart;
import me.mykindos.betterpvp.buildmod.protocol.UploadStatus;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

/** Takes in the files that builders send, one at a time each, and hands them to {@link UploadLibrary}. */
@Singleton
class UploadReceiver implements PluginMessageListener, Listener {

    private static final long MOST_MEGABYTES = 50;

    private final BuildServerPlugin plugin;
    private final UploadLibrary library;
    private final Map<UUID, Incoming> incoming = new HashMap<>();

    @Inject
    UploadReceiver(BuildServerPlugin plugin, UploadLibrary library) {
        this.plugin = plugin;
        this.library = library;
    }

    void register() {
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, UploadPart.CHANNEL, this);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    void start(Player player, StartUpload start) {
        library.requireRoom().whenComplete((room, error) -> {
            if (error == null) {
                accept(player, start);
            } else {
                refuse(player, start.getId(), error);
            }
        });
    }

    private void accept(Player player, StartUpload start) {
        cancel(player);
        if (!player.isOnline()) {
            return;
        }
        try {
            if (start.getSize() <= 0) {
                throw new UploadRefusedException("broken");
            }
            if (start.getSize() > MOST_MEGABYTES * 1024 * 1024) {
                throw new UploadRefusedException("size", Component.text(MOST_MEGABYTES));
            }
            final Path file = Files.createTempFile("upload", null);
            incoming.put(player.getUniqueId(), new Incoming(start, file, Files.newOutputStream(file)));
            tell(player, start.getId(), UploadStatus.SENDING, 0);
        } catch (IOException e) {
            refuse(player, start.getId(), e);
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        final Incoming upload = incoming.get(player.getUniqueId());
        if (upload != null && Builders.isBuilder(player)) {
            // Parts of one that was given up can still arrive
            UploadPart.decode(message).filter(part -> part.getId() == upload.start.getId())
                    .ifPresent(part -> receive(player, upload, part.getBytes()));
        }
    }

    private void receive(Player player, Incoming upload, byte[] bytes) {
        final int id = upload.start.getId();
        try {
            upload.received += bytes.length;
            if (upload.received > upload.start.getSize()) {
                throw new UploadRefusedException("broken");
            }
            upload.out.write(bytes);
        } catch (IOException e) {
            cancel(player);
            refuse(player, id, e);
            return;
        }
        if (upload.received < upload.start.getSize()) {
            tell(player, id, UploadStatus.SENDING, upload.received);
            return;
        }
        incoming.remove(player.getUniqueId());
        close(upload);
        tell(player, id, UploadStatus.CHECKING, upload.received);
        library.add(upload.start.getName(), upload.file).whenComplete((added, error) -> {
            if (error == null) {
                tell(player, id, UploadStatus.DONE, upload.received);
            } else {
                refuse(player, id, error);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cancel(event.getPlayer());
    }

    private void cancel(Player player) {
        final Incoming upload = incoming.remove(player.getUniqueId());
        if (upload != null) {
            close(upload);
            UploadLibrary.delete(upload.file);
        }
    }

    private void close(Incoming upload) {
        try {
            upload.out.close();
        } catch (IOException e) {
            plugin.getSLF4JLogger().warn("Could not close {}", upload.file, e);
        }
    }

    private void refuse(Player player, int id, Throwable error) {
        final UploadRefusedException refusal;
        if ((error instanceof CompletionException ? error.getCause() : error) instanceof UploadRefusedException refused) {
            refusal = refused;
        } else {
            plugin.getSLF4JLogger().error("Could not take in an upload of {}", player.getName(), error);
            refusal = new UploadRefusedException("failed");
        }
        send(player, new UploadStatus(id, UploadStatus.REFUSED, 0, BuildTranslations.plain(player, refusal.getReason())));
    }

    private void tell(Player player, int id, String state, long received) {
        send(player, new UploadStatus(id, state, received, null));
    }

    private void send(Player player, UploadStatus status) {
        player.sendPluginMessage(plugin, BuildModCodec.CHANNEL, BuildModCodec.encode(status));
    }

    @RequiredArgsConstructor
    private static class Incoming {

        private final StartUpload start;
        private final Path file;
        private final OutputStream out;
        private long received;
    }
}
