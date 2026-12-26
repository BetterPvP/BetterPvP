package me.mykindos.betterpvp.buildmod;

import static me.mykindos.betterpvp.buildmod.BuildModTest.expect;
import static me.mykindos.betterpvp.buildmod.BuildModTest.hover;
import static me.mykindos.betterpvp.buildmod.BuildModTest.labels;

import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;

/** Updates the mod from a release of its own, with a key of its own. */
final class UpdateTest {

    private static final int BUILD = 10;
    private static final byte[] JAR = "the new mod".getBytes(StandardCharsets.UTF_8);
    private static final Buttons ANSWER = new Buttons(List.of(new Buttons.Button("one", "minecraft:brush", "Build server")));

    private final ClientGameTestContext context;
    private final Consumer<Object> send;
    private final BuildMod mod = FabricLoader.getInstance().getEntrypoints("client", ClientModInitializer.class).stream()
            .filter(BuildMod.class::isInstance).map(BuildMod.class::cast).findAny().orElseThrow();
    private final Map<String, byte[]> release = new HashMap<>();
    private URI address;
    private KeyPair keys;
    private Path folder;
    private String depends = "{\"minecraft\": \"~26.3\"}";

    UpdateTest(ClientGameTestContext context, Consumer<Object> send) {
        this.context = context;
        this.send = send;
    }

    void run() {
        final ModUpdates real = mod.updates;
        try {
            final HttpServer http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            http.createContext("/", exchange -> {
                final byte[] file = release.get(exchange.getRequestURI().getPath().substring(1));
                exchange.sendResponseHeaders(file == null ? 404 : 200, file == null ? -1 : file.length);
                if (file != null) {
                    exchange.getResponseBody().write(file);
                }
                exchange.close();
            });
            http.start();
            address = URI.create("http://127.0.0.1:" + http.getAddress().getPort() + "/");
            keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            folder = Files.createTempDirectory("mods");
            Files.writeString(folder.resolve("mod.jar"), "the old mod");
            update();
            http.stop(0);
        } catch (IOException | GeneralSecurityException e) {
            throw new IllegalStateException(e);
        } finally {
            mod.updates = real;
        }
    }

    private void update() throws IOException, GeneralSecurityException {
        // Nothing newer
        offer(BUILD, Hello.PROTOCOL, keys);
        start(BUILD, "mod.jar");
        expectNotice(null);
        expect("the buttons", List.of("Build server", "Update mod", "Auto: Off"), labels(context));

        // One that someone else signed, and one that the server is too old for
        offer(BUILD + 1, Hello.PROTOCOL, KeyPairGenerator.getInstance("Ed25519").generateKeyPair());
        start(BUILD, "mod.jar");
        expectNotice(null);
        offer(BUILD + 1, Hello.PROTOCOL + 1, keys);
        start(BUILD, "mod.jar");
        expectNotice(null);

        // Another jar than the signed one
        offer(BUILD + 1, Hello.PROTOCOL, keys);
        release.put("betterpvp-build.jar", "another mod".getBytes(StandardCharsets.UTF_8));
        start(BUILD, "mod.jar");
        expectNotice("The build mod is out of date");
        context.takeScreenshot("update-outdated");
        press(1);
        context.waitFor(client -> mod.updates.getState() == ModUpdates.State.FAILED);
        expect("the mods after a wrong jar", List.of("mod.jar"), mods());

        release.put("betterpvp-build.jar", JAR);
        context.runOnClient(client -> client.gui.setScreen(new PauseScreen(true)));
        context.waitTicks(3);
        context.takeScreenshot("update-menu");
        press(1);
        context.waitFor(client -> mod.updates.getState() == ModUpdates.State.READY);
        expectNotice("Restart the game");
        context.takeScreenshot("update-restart");
        expect("the mods until the next start", List.of("betterpvp-build-11.jar", "mod.jar"), mods());
        expect("the new mod", new String(JAR, StandardCharsets.UTF_8), Files.readString(folder.resolve("betterpvp-build-11.jar")));

        // One that this game can't start
        depends = "{\"minecraft\": \">=99\"}";
        offer(BUILD + 1, Hello.PROTOCOL, keys);
        start(BUILD, "betterpvp-build-11.jar");
        expectNotice("The build mod is out of date");
        expect("whether it can be updated", false, canUpdate());
        depends = "{\"minecraft\": \"~26.3\"}";
        offer(BUILD + 1, Hello.PROTOCOL, keys);

        // The next start is one of the new mod
        start(BUILD + 1, "betterpvp-build-11.jar");
        expectNotice(null);
        expect("the mods after the next start", List.of("betterpvp-build-11.jar"), mods());

        // By itself, also after another start
        press(2);
        context.waitTicks(3);
        offer(BUILD + 2, Hello.PROTOCOL, keys);
        release.remove("betterpvp-build.jar");
        start(BUILD + 1, "betterpvp-build-11.jar");
        context.waitFor(client -> mod.updates.getState() == ModUpdates.State.FAILED);
        expect("whether it can be tried again", true, canUpdate());
        // One that this game can't start came out since it looked
        depends = "{\"minecraft\": \">=99\"}";
        offer(BUILD + 3, Hello.PROTOCOL, keys);
        press(1);
        context.waitTicks(20);
        expect("the update to one that can't start", ModUpdates.State.FAILED, mod.updates.getState());
        expect("the mods after that one", List.of("betterpvp-build-11.jar"), mods());
        depends = "{\"minecraft\": \"~26.3\"}";
        // And then one that it can
        offer(BUILD + 3, Hello.PROTOCOL, keys);
        press(1);
        context.waitFor(client -> mod.updates.getState() == ModUpdates.State.READY);
        expect("the setting", "Auto: On", labels(context).getLast());
        expect("whether the button works", false, canUpdate());
        expect("the mods after that", List.of("betterpvp-build-11.jar", "betterpvp-build-13.jar"), mods());

        // A server that it doesn't work with
        release.clear();
        start(BUILD, "mod.jar");
        send.accept(new Buttons(Hello.PROTOCOL + 1, Hello.PROTOCOL + 1, List.of(new Buttons.Button("update", "minecraft:hopper", "Get the mod", "https://example.com/mod.jar"))));
        expectNotice("The build mod is too old");
        expect("the way out when there is no release", List.of("Get the mod", "Update mod", "Auto: On"), labels(context));
        send.accept(new OpenScreen(OpenScreen.BUILDS));
        context.waitTicks(3);
        expect("a screen while it is off", null, context.computeOnClient(client -> client.gui.screen()));
        send.accept(new Buttons(0, Hello.PROTOCOL - 1, ANSWER.getButtons()));
        expectNotice("The build mod is newer than this server");
        expect("the buttons while it is off", List.of("Update mod", "Auto: On"), labels(context));
    }

    private boolean canUpdate() {
        return context.<Boolean, RuntimeException>computeOnClient(client -> mod.updates.canUpdate());
    }

    /** Starts the mod as a build of its own, and lets the server answer. */
    private void start(int build, String jar) {
        context.runOnClient(client -> mod.updates = new ModUpdates(address, keys.getPublic(), build, folder.resolve(jar), folder.resolve("settings.properties"), Minecraft.getInstance()));
        send.accept(ANSWER);
        context.waitTicks(20);
    }

    private void offer(int build, int protocol, KeyPair signer) throws GeneralSecurityException {
        final byte[] said = "{\"build\": %d, \"protocol\": %d, \"depends\": %s, \"sha256\": \"%s\"}\n".formatted(build, protocol, depends, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(JAR)))
                .getBytes(StandardCharsets.UTF_8);
        final Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(signer.getPrivate());
        signature.update(said);
        release.put("betterpvp-build.signed", (Base64.getEncoder().encodeToString(signature.sign()) + "\n" + new String(said, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8));
        release.put("betterpvp-build.jar", JAR);
    }

    private void press(int index) {
        context.runOnClient(client -> client.gui.setScreen(new PauseScreen(true)));
        hover(context, index);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.runOnClient(client -> client.gui.setScreen(null));
    }

    private List<String> mods() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).filter(name -> !name.endsWith(".properties")).sorted().toList();
        }
    }

    private void expectNotice(String title) {
        context.waitTicks(5);
        expect("the notice", title, context.computeOnClient(client -> mod.updates.notice().map(notice -> notice.getTitle().getString()).orElse(null)));
    }
}
