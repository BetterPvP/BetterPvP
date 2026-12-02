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
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.PositionElement;
import org.geysermc.mcprotocollib.protocol.packet.common.clientbound.ClientboundDisconnectPacket;
import org.geysermc.mcprotocollib.protocol.packet.common.clientbound.ClientboundResourcePackPushPacket;
import org.geysermc.mcprotocollib.protocol.packet.common.serverbound.ServerboundResourcePackPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundLoginPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundRespawnPacket;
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
import java.util.concurrent.ThreadLocalRandom;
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
    // The last packets received, for failure messages
    private final List<String> recent = new CopyOnWriteArrayList<>();
    // Every packet received, for tests that wait on one
    private final List<Packet> received = new CopyOnWriteArrayList<>();
    private final Object receivedLock = new Object();
    private final Object chatLock = new Object();

    private volatile Vector3d position;
    private volatile float yaw;
    private volatile float pitch;
    private volatile boolean loaded;
    private int ticks;
    private boolean movedThisTick;
    private boolean respawned;
    private final Object teleports = new Object();
    private int teleportCount;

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

    /** A fresh player name, so every test starts as a new player. */
    public static String randomName() {
        return "Smoke" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
    }

    /** The UUID an offline-mode server gives this name. */
    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private void handle(Packet packet) {
        synchronized (receivedLock) {
            received.add(packet);
            if (received.size() > 2000) {
                received.remove(0);
            }
            receivedLock.notifyAll();
        }
        recent.add(packet.getClass().getSimpleName());
        if (recent.size() > 40) {
            recent.remove(0);
        }
        switch (packet) {
            case ClientboundLoginPacket ignored -> ticker.scheduleAtFixedRate(this::tick, 50, 50, TimeUnit.MILLISECONDS);
            case ClientboundPlayerPositionPacket teleport -> ticker.execute(() -> teleport(teleport));
            case ClientboundRespawnPacket ignored -> ticker.execute(() -> respawned = true);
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

    // Runs on the ticker, so the confirmation and the regular position updates never share a client tick
    private void teleport(ClientboundPlayerPositionPacket teleport) {
        final List<PositionElement> relative = teleport.getRelatives();
        final Vector3d to = teleport.getPosition();
        final Vector3d from = position == null ? Vector3d.ZERO : position;
        position = Vector3d.from(
                relative.contains(PositionElement.X) ? from.getX() + to.getX() : to.getX(),
                relative.contains(PositionElement.Y) ? from.getY() + to.getY() : to.getY(),
                relative.contains(PositionElement.Z) ? from.getZ() + to.getZ() : to.getZ());
        yaw = relative.contains(PositionElement.Y_ROT) ? yaw + teleport.getYRot() : teleport.getYRot();
        pitch = relative.contains(PositionElement.X_ROT) ? pitch + teleport.getXRot() : teleport.getXRot();
        session.send(new ServerboundAcceptTeleportationPacket(teleport.getId(), position.getX(), position.getY(),
                position.getZ(), yaw, pitch));
        movedThisTick = true;
        synchronized (teleports) {
            teleportCount++;
            teleports.notifyAll();
        }
        // A client says it has loaded once it joins and again after every respawn or change of world
        if (!loaded || respawned) {
            loaded = true;
            respawned = false;
            session.send(ServerboundPlayerLoadedPacket.INSTANCE);
            joined.complete(null);
        }
    }

    // A 26.3 server takes at most one position per client tick, and a client ends every tick with a tick end.
    // Vanilla clients also send their position at least once a second.
    private void tick() {
        if (!session.isConnected()) {
            return;
        }
        if (loaded && ++ticks % 20 == 0 && !movedThisTick) {
            session.send(new ServerboundMovePlayerPosRotPacket(true, false, position.getX(), position.getY(),
                    position.getZ(), yaw, pitch));
        }
        movedThisTick = false;
        session.send(ServerboundClientTickEndPacket.INSTANCE);
    }

    /** How many teleports the server has sent so far, to wait for the next one with {@link #awaitTeleport}. */
    public int teleports() {
        synchronized (teleports) {
            return teleportCount;
        }
    }

    /** Waits until the server has sent more than {@code seen} teleports. */
    public void awaitTeleport(int seen, Duration timeout) throws InterruptedException, TimeoutException {
        final long deadline = System.nanoTime() + timeout.toNanos();
        synchronized (teleports) {
            while (teleportCount <= seen) {
                final long left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                if (left <= 0) {
                    throw new TimeoutException(name + " was never teleported. Last packets: " + recent);
                }
                teleports.wait(left);
            }
        }
    }

    /** Sends a packet as the client would. */
    public void send(Packet packet) {
        session.send(packet);
    }

    /** Waits for a packet of {@code type} matching {@code test}, including packets that arrived before the call. */
    public <T extends Packet> T awaitPacket(Class<T> type, Predicate<T> test, Duration timeout)
            throws InterruptedException, TimeoutException {
        final long deadline = System.nanoTime() + timeout.toNanos();
        synchronized (receivedLock) {
            while (true) {
                for (Packet packet : received) {
                    if (type.isInstance(packet) && test.test(type.cast(packet))) {
                        return type.cast(packet);
                    }
                }
                final long left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                if (left <= 0) {
                    throw new TimeoutException(name + " never received a matching " + type.getSimpleName()
                            + ". Last packets: " + recent);
                }
                receivedLock.wait(left);
            }
        }
    }

    /** How many packets of {@code type} matching {@code test} the bot has received so far. */
    public <T extends Packet> long count(Class<T> type, Predicate<T> test) {
        return received.stream().filter(type::isInstance).map(type::cast).filter(test).count();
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
