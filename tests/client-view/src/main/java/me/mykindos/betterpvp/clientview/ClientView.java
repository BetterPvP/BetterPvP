package me.mykindos.betterpvp.clientview;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Joins the server in BPVP_VIEW_SERVER, plays the scene in BPVP_VIEW_SCENE and leaves. */
public final class ClientView implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        final Scene scene = new Scene(context, Path.of(System.getenv("BPVP_VIEW_OUT")));
        final List<Runnable> steps = read(scene, Path.of(System.getenv("BPVP_VIEW_SCENE")));
        context.getInput().resizeWindow(1920, 1080);
        try {
            join(context, System.getenv("BPVP_VIEW_SERVER"));
            // The game's own notices about chat cover a corner of the screen until then
            scene.read("wait 15").run();
            steps.forEach(Runnable::run);
        } catch (RuntimeException | AssertionError e) {
            scene.shot("failed");
            throw e;
        }
        context.runOnClient(client -> client.disconnect(new TitleScreen(), false));
        context.waitForScreen(TitleScreen.class);
        // Leaving unloads the resource pack, and the renderer crashes when the game closes during that
        context.waitFor(client -> client.gui.overlay() == null, 60 * 20);
    }

    private static List<Runnable> read(Scene scene, Path file) {
        final List<Runnable> steps = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(file)) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                try {
                    steps.add(scene.read(line.trim()));
                } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
                    throw new IllegalArgumentException("Can't read this step of " + file + ": " + line, e);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return steps;
    }

    private static void join(ClientGameTestContext context, String address) {
        context.runOnClient(client -> {
            final ServerData server = new ServerData("view", address, ServerData.Type.OTHER);
            // Answers yes to the server's resource pack, so menus and items look as they do for players
            server.setResourcePackStatus(ServerData.ServerPackStatus.ENABLED);
            ConnectScreen.startConnecting(client.gui.screen(), client, ServerAddress.parseString(address), server, false, null);
        });
        final long deadline = System.nanoTime() + Duration.ofMinutes(3).toNanos();
        while (!context.computeOnClient(client -> client.level != null && !(client.gui.screen() instanceof LevelLoadingScreen))) {
            if (context.computeOnClient(client -> client.gui.screen() instanceof DisconnectedScreen)) {
                throw new IllegalStateException("The server turned the client away, see failed.png");
            }
            if (System.nanoTime() > deadline) {
                throw new IllegalStateException("The client did not join in 3 minutes");
            }
            context.waitTick();
        }
    }
}
