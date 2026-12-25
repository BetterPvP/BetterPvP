package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;

/** Starts the game with the mod, joins a server that plays the part of ours and uses the buttons it sends. */
public final class EscapeMenuTest implements FabricClientGameTest {

    private final BlockingQueue<Object> received = new LinkedBlockingQueue<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        ServerPlayNetworking.registerGlobalReceiver(BuildPayload.TYPE, (payload, player) ->
                received.add(payload.read().orElseThrow()));

        context.getInput().resizeWindow(1920, 1080);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksDownload();
            expect("a hello in singleplayer", new Hello(Hello.PROTOCOL), take(context));
            expect("buttons in singleplayer", List.of(), labels(context));
        }

        try (TestDedicatedServerContext server = context.worldBuilder().createServer()) {
            try (TestDedicatedServerConnection connection = server.connect()) {
                connection.waitForChunksRender();
                expect("a hello", new Hello(Hello.PROTOCOL), take(context));
                expect("buttons before the server sent any", List.of(), labels(context));

                server.runOnServer(running -> ServerPlayNetworking.send(connection.getServerPlayer(), BuildPayload.of(
                        new Buttons(List.of(new Buttons.Button("one", "minecraft:brush", "Build server"),
                                new Buttons.Button("two", "minecraft:oak_door", "Leave"),
                                new Buttons.Button("broken", "Oak Door", "Broken"), new Buttons.Button(null, null, null))))));
                connection.waitForClientboundPackets();
                expect("buttons", List.of("Build server", "Leave"), labels(context));

                context.runOnClient(client -> client.gui.setScreen(new PauseScreen(true)));
                hover(context, 1);
                context.takeScreenshot("escape-menu");
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                expect("the press", new Press("two"), take(context));
                expect("an open screen after the press", null, context.computeOnClient(client -> client.gui.screen()));
            }
            try (TestDedicatedServerConnection connection = server.connect()) {
                connection.waitForChunksDownload();
                expect("buttons after joining again", List.of(), labels(context));
            }
        }
    }

    private Object take(ClientGameTestContext context) {
        context.waitFor(client -> !received.isEmpty());
        return received.remove();
    }

    /** The labels of the mod's buttons in a fresh escape menu. */
    private static List<String> labels(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            final Screen menu = new PauseScreen(true);
            client.gui.setScreen(menu);
            final List<String> labels = Screens.getWidgets(menu).stream().filter(IconButton.class::isInstance)
                    .map(button -> button.getMessage().getString()).toList();
            client.gui.setScreen(null);
            return labels;
        });
    }

    private static void hover(ClientGameTestContext context, int index) {
        final double[] position = context.computeOnClient(client -> {
            final IconButton button = Screens.getWidgets(client.gui.screen()).stream()
                    .filter(IconButton.class::isInstance).map(IconButton.class::cast).toList().get(index);
            final double scale = client.getWindow().getGuiScale();
            return new double[]{(button.getX() + IconButton.SIZE / 2.0) * scale, (button.getY() + IconButton.SIZE / 2.0) * scale};
        });
        context.getInput().setCursorPos(position[0], position[1]);
        context.waitTicks(3);
    }

    private static void expect(String what, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("Expected %s to be %s but got %s".formatted(what, expected, actual));
        }
    }
}
