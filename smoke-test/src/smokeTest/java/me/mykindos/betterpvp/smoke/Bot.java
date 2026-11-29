package me.mykindos.betterpvp.smoke;

import lombok.Getter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import org.cloudburstmc.math.vector.Vector3d;
import org.geysermc.mcprotocollib.network.Session;
import org.geysermc.mcprotocollib.network.event.session.DisconnectedEvent;
import org.geysermc.mcprotocollib.network.event.session.SessionAdapter;
import org.geysermc.mcprotocollib.network.factory.ClientNetworkSessionFactory;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.network.session.ClientNetworkSession;
import org.geysermc.mcprotocollib.protocol.MinecraftProtocol;
import org.geysermc.mcprotocollib.protocol.data.game.ResourcePackStatus;
import org.geysermc.mcprotocollib.protocol.packet.common.clientbound.ClientboundDisconnectPacket;
import org.geysermc.mcprotocollib.protocol.packet.common.clientbound.ClientboundResourcePackPushPacket;
import org.geysermc.mcprotocollib.protocol.packet.common.serverbound.ServerboundResourcePackPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundLoginPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundSystemChatPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundChatCommandPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundClientTickEndPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundPlayerLoadedPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.ServerboundAcceptTeleportationPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundMovePlayerPosRotPacket;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

/**
 * A headless offline-mode client. It answers what the server expects of a real client each tick (teleport
 * confirmations, tick ends, a position now and then) and records the chat it receives.
 */
public final class Bot implements AutoCloseable {

    @Getter
    private final String name;
    private final ClientNetworkSession session;
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor();
    private final CompletableFuture<Void> joined = new CompletableFuture<>();
    private final CompletableFuture<Component> disconnected = new CompletableFuture<>();
    private final List<String> chat = new CopyOnWriteArrayList<>();
    private final Object chatLock = new Object();

    private volatile Vector3d position;
    private volatile float yaw;
    private volatile float pitch;
    private volatile boolean loaded;
    private int ticks;

    private Bot(String name, String host, int port) {
        this.name = name;
        this.session = ClientNetworkSessionFactory.factory()
                .setAddress(host, port)
                .setProtocol(new MinecraftProtocol(name))
                .create();
        session.addListener(new SessionAdapter() {
            @Override
            public void packetReceived(Session session, Packet packet) {
                handle(packet);
            }

            @Override
            public void disconnected(DisconnectedEvent event) {
                disconnected.complete(event.getReason());
                joined.completeExceptionally(new IllegalStateException(name + " was disconnected before joining: "
                        + plain(event.getReason()), event.getCause()));
                ticker.shutdownNow();
            }
        });
    }

    /** Connects and waits until the server has put the bot in the world. */
    public static Bot join(SmokeServer server, String name, Duration timeout) throws Exception {
        final Bot bot = new Bot(name, server.host(), server.port());
        bot.session.connect(true);
        try {
            bot.joined.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            bot.close();
            throw e;
        }
        return bot;
    }

    /** The UUID an offline-mode server gives this name. */
    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private void handle(Packet packet) {
        switch (packet) {
            case ClientboundLoginPacket ignored -> ticker.scheduleAtFixedRate(this::tick, 50, 50, TimeUnit.MILLISECONDS);
            case ClientboundPlayerPositionPacket teleport -> {
                position = teleport.getPosition();
                yaw = teleport.getYRot();
                pitch = teleport.getXRot();
                session.send(new ServerboundAcceptTeleportationPacket(teleport.getId(), position.getX(), position.getY(),
                        position.getZ(), yaw, pitch));
                session.send(new ServerboundMovePlayerPosRotPacket(false, false, position.getX(), position.getY(),
                        position.getZ(), yaw, pitch));
                if (!loaded) {
                    loaded = true;
                    session.send(ServerboundPlayerLoadedPacket.INSTANCE);
                    joined.complete(null);
                }
            }
            case ClientboundSystemChatPacket message when !message.isOverlay() -> {
                synchronized (chatLock) {
                    chat.add(plain(message.getContent()));
                    chatLock.notifyAll();
                }
            }
            case ClientboundResourcePackPushPacket pack -> {
                session.send(new ServerboundResourcePackPacket(pack.getId(), ResourcePackStatus.ACCEPTED));
                session.send(new ServerboundResourcePackPacket(pack.getId(), ResourcePackStatus.SUCCESSFULLY_LOADED));
            }
            case ClientboundDisconnectPacket kick -> disconnected.complete(kick.getReason());
            default -> {
            }
        }
    }

    // A vanilla client ends every tick with a tick end and sends its position at least once a second
    private void tick() {
        if (!session.isConnected()) {
            return;
        }
        if (loaded && ++ticks % 20 == 0) {
            final Vector3d at = position;
            session.send(new ServerboundMovePlayerPosRotPacket(false, false, at.getX(), at.getY(), at.getZ(), yaw, pitch));
        }
        session.send(ServerboundClientTickEndPacket.INSTANCE);
    }

    /** Runs a command as the player would type it, without the leading slash. */
    public void command(String command) {
        session.send(new ServerboundChatCommandPacket(command));
    }

    /** Waits for a chat line matching {@code test}, including lines that arrived before the call. */
    public String awaitChat(Predicate<String> test, Duration timeout) throws InterruptedException, TimeoutException {
        final long deadline = System.nanoTime() + timeout.toNanos();
        synchronized (chatLock) {
            while (true) {
                for (String line : chat) {
                    if (test.test(line)) {
                        return line;
                    }
                }
                final long left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                if (left <= 0) {
                    throw new TimeoutException(name + " saw no matching chat line. It saw: " + chat);
                }
                chatLock.wait(left);
            }
        }
    }

    public List<String> chat() {
        return List.copyOf(chat);
    }

    public boolean isConnected() {
        return session.isConnected() && !disconnected.isDone();
    }

    /** Why the server dropped the bot, once it has. */
    public CompletableFuture<Component> disconnectReason() {
        return disconnected;
    }

    /** Leaves the way a player closing the game does. */
    public void quit(Duration timeout) throws Exception {
        session.disconnect("Quit");
        disconnected.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public void close() {
        ticker.shutdownNow();
        if (session.isConnected()) {
            session.disconnect("Closed");
        }
    }

    /** Flattens a component to its text, with translation keys standing in for translated text. */
    public static String plain(Component component) {
        if (component == null) {
            return "";
        }
        final StringBuilder out = new StringBuilder();
        if (component instanceof TextComponent text) {
            out.append(text.content());
        } else if (component instanceof TranslatableComponent translatable) {
            out.append(translatable.key());
            translatable.arguments().forEach(argument -> out.append(' ').append(plain(argument.asComponent())));
        }
        component.children().forEach(child -> out.append(plain(child)));
        return out.toString();
    }
}
