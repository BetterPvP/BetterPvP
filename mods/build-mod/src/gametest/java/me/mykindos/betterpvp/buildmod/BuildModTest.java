package me.mykindos.betterpvp.buildmod;

import com.mojang.blaze3d.platform.InputConstants;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import me.mykindos.betterpvp.buildmod.protocol.AimModel;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Center;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.CreateBuild;
import me.mykindos.betterpvp.buildmod.protocol.CreatePlot;
import me.mykindos.betterpvp.buildmod.protocol.Datapoint;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.DatapointChanged;
import me.mykindos.betterpvp.buildmod.protocol.DatapointRemoved;
import me.mykindos.betterpvp.buildmod.protocol.DatapointTypeList;
import me.mykindos.betterpvp.buildmod.protocol.Datapoints;
import me.mykindos.betterpvp.buildmod.protocol.DeleteUpload;
import me.mykindos.betterpvp.buildmod.protocol.EnterBuild;
import me.mykindos.betterpvp.buildmod.protocol.EnterStructure;
import me.mykindos.betterpvp.buildmod.protocol.FindAnimations;
import me.mykindos.betterpvp.buildmod.protocol.FindBuilds;
import me.mykindos.betterpvp.buildmod.protocol.FindChoices;
import me.mykindos.betterpvp.buildmod.protocol.FindPicture;
import me.mykindos.betterpvp.buildmod.protocol.FindStructureBlocks;
import me.mykindos.betterpvp.buildmod.protocol.FindStructures;
import me.mykindos.betterpvp.buildmod.protocol.FindUploads;
import me.mykindos.betterpvp.buildmod.protocol.GoTo;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.HideModels;
import me.mykindos.betterpvp.buildmod.protocol.LoadUpload;
import me.mykindos.betterpvp.buildmod.protocol.Effects;
import me.mykindos.betterpvp.buildmod.protocol.FindEffects;
import me.mykindos.betterpvp.buildmod.protocol.FindModelMotion;
import me.mykindos.betterpvp.buildmod.protocol.ModelMotion;
import me.mykindos.betterpvp.buildmod.protocol.ModelAnimations;
import me.mykindos.betterpvp.buildmod.protocol.Noclip;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import me.mykindos.betterpvp.buildmod.protocol.MissingModel;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.PublishBuild;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import me.mykindos.betterpvp.buildmod.protocol.PublishStructures;
import me.mykindos.betterpvp.buildmod.protocol.PutDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.RemoveDatapoint;
import me.mykindos.betterpvp.buildmod.protocol.TurnIntoModels;
import me.mykindos.betterpvp.buildmod.protocol.ResizePlot;
import me.mykindos.betterpvp.buildmod.protocol.StartUpload;
import me.mykindos.betterpvp.buildmod.protocol.StructureBlocks;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import me.mykindos.betterpvp.buildmod.protocol.UploadPart;
import me.mykindos.betterpvp.buildmod.protocol.UploadStatus;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import me.mykindos.betterpvp.buildmod.protocol.Visit;
import me.mykindos.betterpvp.datapoint.DatapointProperty;
import me.mykindos.betterpvp.datapoint.DatapointType;
import me.mykindos.betterpvp.datapoint.Shape;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.material.MapColor;

/** Starts the game with the mod, joins a server that plays the part of ours and uses what it sends. */
public final class BuildModTest implements FabricClientGameTest {

    private final BlockingQueue<Object> received = new LinkedBlockingQueue<>();
    /** Taken and asked for in between everything else. */
    private final BlockingQueue<Object> pictures = new LinkedBlockingQueue<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        ServerPlayNetworking.registerGlobalReceiver(BuildPayload.TYPE, (payload, player) -> {
            final Object message = payload.read().orElseThrow();
            (message instanceof BuildPicture || message instanceof FindPicture ? pictures : received).add(message);
        });
        ServerPlayNetworking.registerGlobalReceiver(UploadPayload.TYPE, (payload, player) ->
                received.add(UploadPart.decode(payload.message).orElseThrow()));

        context.getInput().resizeWindow(1920, 1080);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksDownload();
            expect("a hello in singleplayer", new Hello(Hello.PROTOCOL), take(context));
            expect("buttons in singleplayer", List.of(), labels(context));
        }

        // The server waits for the client, and a slow machine can need a minute for one frame
        final Properties settings = new Properties();
        settings.setProperty("max-tick-time", "-1");
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(settings)) {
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

                seeMenu(context);
                context.runOnClient(client -> client.gui.setScreen(new PauseScreen(true)));
                hover(context, 1);
                context.takeScreenshot("escape-menu");
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                expect("the press", new Press("two"), take(context));
                expect("an open screen after the press", null, context.computeOnClient(client -> client.gui.screen()));

                seeDatapoints(context, server, connection);
                placeDatapoints(context, server, connection);
                useTheList(context, server, connection);
                upload(context, server, connection);

                server.runOnServer(running -> ServerPlayNetworking.send(connection.getServerPlayer(), BuildPayload.of(
                        new Buttons(List.of(new Buttons.Button("file", "minecraft:brush", "File", "file:///etc/passwd"),
                                new Buttons.Button("update", "minecraft:hopper", "Update the mod", "https://example.com/mod.jar"))))));
                connection.waitForClientboundPackets();
                expect("buttons with a web address", List.of("Update the mod"), labels(context));
                context.runOnClient(client -> client.gui.setScreen(new PauseScreen(true)));
                hover(context, 0);
                context.takeScreenshot("update");
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitForScreen(ConfirmLinkScreen.class);
                context.takeScreenshot("update-link");
                expect("what a link tells the server", List.of(), List.copyOf(received));
                context.runOnClient(client -> client.gui.setScreen(null));
                new UpdateTest(context, message -> server.runOnServer(running -> ServerPlayNetworking.send(connection.getServerPlayer(), BuildPayload.of(message)))).run();
            }
            try (TestDedicatedServerConnection connection = server.connect()) {
                connection.waitForChunksDownload();
                expect("buttons after joining again", List.of(), labels(context));
            }
        }
    }

    /** One of each shape in front of the player, with two people. */
    private static void seeDatapoints(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        final Consumer<Object> send = message -> server.runOnServer(running ->
                ServerPlayNetworking.send(connection.getServerPlayer(), BuildPayload.of(message)));
        final int[] at = context.computeOnClient(client -> {
            client.player.setYRot(0);
            client.player.setXRot(15);
            return new int[]{client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ()};
        });
        final DatapointProperty name = DatapointProperty.of("name", DatapointProperty.Kind.TEXT, "Name", "On the nameplate").require();
        final List<DatapointType> types = List.of(
                DatapointType.builder().id("npc").name("NPC").group("General").icon("villager_spawn_egg").person(true).shape(Shape.PERSPECTIVE).shape(Shape.POINT).property(name)
                        .property(DatapointProperty.of("model", DatapointProperty.Kind.MODEL, "Model", "What it looks like"))
                        .property(DatapointProperty.of("talk", DatapointProperty.Kind.FLAG, "Talks", "Says hello to who comes near")).build(),
                DatapointType.builder().id("arrival").name("Arrival").group("Ships").icon("ender_eye").viewpoint(true).shape(Shape.PERSPECTIVE).build(),
                DatapointType.builder().id("flame").name("Tribal Flame").group("Clans").shape(Shape.POINT).build(),
                DatapointType.builder().id("peace").name("No fighting").group("Clans").shape(Shape.BOX).shape(Shape.POLYGON).build(),
                DatapointType.builder().id("route").name("Route").group("General").shape(Shape.PATH).property(DatapointProperty.id("Names it")).build(),
                DatapointType.builder().id(Datapoint.MODEL).name("Model").group("Models").shape(Shape.PERSPECTIVE)
                        .property(DatapointProperty.of("model", DatapointProperty.Kind.MODEL, "Model", "What it looks like").require())
                        .property(DatapointProperty.of("animation", DatapointProperty.Kind.ANIMATION, "Animation", "What it does"))
                        .property(DatapointProperty.of("size", DatapointProperty.Kind.NUMBER, "Size", "How large"))
                        .property(DatapointProperty.of("speed", DatapointProperty.Kind.NUMBER, "Speed", "How fast"))
                        .property(DatapointProperty.of("color", DatapointProperty.Kind.COLOR, "Colour", "Hex or a colour name")).build(),
                DatapointType.builder().id(Datapoint.PROP).name("Prop").group("General").icon("no_such_item").shape(Shape.PERSPECTIVE)
                        .property(DatapointProperty.of("model", DatapointProperty.Kind.MODEL, "Model", "What it looks like"))
                        .property(DatapointProperty.of("size", DatapointProperty.Kind.NUMBER, "Size", "How large"))
                        .property(DatapointProperty.of("name", DatapointProperty.Kind.TEXT, "Name", "Label above it")).build(),
                DatapointType.builder().id("broken").build());
        send.accept(new DatapointTypeList(types));
        final DatapointView view = new DatapointView();
        view.setTypes(types);
        final List<Integer> colors = Stream.of(datapoint("any", "arrival", Shape.PERSPECTIVE, Map.of(), at, 0, 0, 0), datapoint("any", "flame", Shape.POINT, Map.of(), at, 0, 0, 0),
                datapoint("any", Datapoint.MODEL, Shape.PERSPECTIVE, Map.of(), at, 0, 0, 0)).map(view::colorOf).toList();
        expect("a color of its own for each", 3L, colors.stream().distinct().count());
        expect("colors that are green like the ground", List.of(), colors.stream().filter(color -> ARGB.green(color) > ARGB.red(color) && ARGB.green(color) > ARGB.blue(color) + 40).toList());
        final Datapoint ada = datapoint("1", "npc", Shape.PERSPECTIVE, Map.of("name", "Ada"), at, 3, 0, 6);
        send.accept(new Datapoints(true, List.of(), List.of(ada, datapoint("2", "npc", Shape.POINT, Map.of("name", "Tovan"), at, 5, 0, 8),
                datapoint("3", "arrival", Shape.PERSPECTIVE, Map.of(), at, -1, 0, 6), datapoint("4", "flame", Shape.POINT, Map.of(), at, 1, 1, 6),
                datapoint("5", "peace", Shape.BOX, Map.of(), at, -9, 0, 9, -6, 2, 12),
                datapoint("6", "peace", Shape.POLYGON, Map.of(), at, -3, 0, 12, 0, 1, 14, 1, 0, 13, 4, 1, 15),
                datapoint("7", "route", Shape.PATH, Map.of("id", "docks"), at, -5, 0.1, 5, -4, 0.1, 8, -2, 0.1, 9),
                datapoint("8", null, Shape.POINT, Map.of(), at, 6, 0.5, 6), datapoint(null, "npc", Shape.POINT, Map.of(), at, 0, 0, 0))));
        send.accept(new Datapoints(false, List.of(), List.of(datapoint("9", "flame", Shape.POINT, Map.of(), at, -3, 1, 6))));
        context.waitTicks(10);
        context.takeScreenshot("datapoints");
        send.accept(new DatapointRemoved("2"));
        send.accept(new DatapointChanged(datapoint("1", "npc", Shape.PERSPECTIVE, Map.of("name", "Oskar"), at, 5, 0, 6)));
        context.waitTicks(5);
        context.takeScreenshot("datapoints-changed");
        send.accept(new Datapoints(true, List.of(), List.of()));
    }

    /** The bar, a new datapoint with every kind of field, what the server says about it, and changing what is there. */
    private void placeDatapoints(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        final Consumer<Object> send = message -> server.runOnServer(running ->
                ServerPlayNetworking.send(connection.getServerPlayer(), BuildPayload.of(message)));
        final int slot = context.computeOnClient(client -> client.player.getInventory().getSelectedSlot());
        context.getInput().pressKey(InputConstants.KEY_C);
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(3);
        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitTicks(3);
        expect("what keys do that were pressed without the bar", null, context.computeOnClient(client -> client.gui.screen()));
        expect("what those keys send", List.of(), List.copyOf(received));
        context.takeScreenshot("bar");
        context.getInput().pressKey(InputConstants.KEY_3);
        context.waitForScreen(TypeScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("types-box");
        expect("the types that can be a box", List.of("No fighting"), types(context));
        press(context, "Back");
        context.waitTicks(2);
        context.getInput().scroll(-1);
        context.waitTicks(2);
        context.getInput().scroll(1);
        context.runOnClient(client -> client.player.setXRot(40));
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(TypeScreen.class);
        clickType(context, "No fighting");
        expect("the screen with a type in the hand", null, context.computeOnClient(client -> client.gui.screen()));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.runOnClient(client -> client.player.setYRot(25));
        context.waitTicks(5);
        context.takeScreenshot("bar-box");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        final PutDatapoint area = (PutDatapoint) take(context);
        expect("a type with nothing to fill in", "peace", area.getDatapoint().getType());
        expect("the corners of the box", 2, area.getDatapoint().getPositions().size());
        // The next one, before the server has answered
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        final PutDatapoint next = (PutDatapoint) take(context);
        expect("the type that stays in the hand", "peace", next.getDatapoint().getType());
        send.accept(new DatapointAnswer(area.getRequest(), "This is inside another one.", null));
        context.waitForScreen(DatapointScreen.class);
        send.accept(new DatapointAnswer(next.getRequest(), null, null));
        context.waitTicks(3);
        press(context, "Cancel");
        context.waitTicks(3);

        // A person, with a new property that nobody defined
        context.getInput().pressKey(InputConstants.KEY_2);
        context.waitForScreen(TypeScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("types");
        expect("the types that can be a perspective, without models", List.of("Arrival", "NPC", "Prop"), types(context));
        context.getInput().typeChars("npc");
        context.waitTicks(3);
        context.takeScreenshot("types-search");
        expect("the types with that name", List.of("NPC"), types(context));
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitFor(client -> client.gui.screen() == null);
        context.getInput().scroll(1);
        context.waitTicks(3);
        context.takeScreenshot("type-in-hand");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(DatapointScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("properties-new");
        press(context, "1 left to fill in");
        expect("a datapoint without its name", List.of(), List.copyOf(received));
        typeInto(context, 0, "Ada");
        pressInForm(context, "Add property");
        context.waitForScreen(PickScreen.class);
        context.getInput().typeChars("Mood");
        context.waitTicks(3);
        context.takeScreenshot("add-property");
        clickLine(context, "Mood");
        context.waitForScreen(DatapointScreen.class);
        typeInto(context, 1, "happy");
        pressInForm(context, "Add property");
        context.waitForScreen(PickScreen.class);
        clickLine(context, "Model");
        context.waitForScreen(DatapointScreen.class);
        pressInForm(context, "Model");
        expect("the models", new FindChoices("npc", "model", ""), take(context));
        send.accept(new Choices("npc", "model", "", 300, List.of("guard", "smith")));
        context.waitTicks(5);
        context.takeScreenshot("choices");
        press(context, "Back");
        pressInForm(context, "Model");
        expect("the models once more", new FindChoices("npc", "model", ""), take(context));
        send.accept(new Choices("npc", "model", "", 2, List.of("guard", "smith")));
        context.waitTicks(5);
        clickLine(context, "smith");
        context.waitForScreen(DatapointScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("properties");
        press(context, "Save");
        final PutDatapoint put = (PutDatapoint) take(context);
        expect("the properties", Map.of("name", "Ada", "Mood", "happy", "model", "smith"), put.getDatapoint().getProperties());
        expect("the id of a new one", null, put.getDatapoint().getId());
        // The builder looks at 25 degrees, and the figure faces them before the wheel turns it by 15
        expect("the way it looks", 240F, put.getDatapoint().getYaw());
        expect("whether it stands where the mouse was", false, context.<Boolean, RuntimeException>computeOnClient(client -> client.player.getZ() == put.getDatapoint().getPositions().getFirst().getZ()));
        send.accept(new DatapointAnswer(put.getRequest(), "There is no model called smith.", "model"));
        context.waitTicks(5);
        context.takeScreenshot("properties-refused");
        press(context, "Save");
        final PutDatapoint again = (PutDatapoint) take(context);
        // Someone can be back in the types before the server has saved it
        pressInForm(context, "Type");
        context.waitForScreen(TypeScreen.class);
        send.accept(new DatapointAnswer(again.getRequest(), null, null));
        context.waitFor(client -> client.gui.screen() == null);

        // In front of the eyes of the player
        final int[] at = context.computeOnClient(client -> {
            client.player.setYRot(0);
            client.player.setXRot(10);
            return new int[]{client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ()};
        });
        send.accept(new DatapointChanged(datapoint("1", "npc", Shape.PERSPECTIVE, Map.of("name", "Ada", "old", "kept"), at, 0, 0, 4)));
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        expect("the screen after a right click empties the hand", null, context.computeOnClient(client -> client.gui.screen()));
        context.takeScreenshot("aimed-at");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("properties-existing");
        press(context, "Move");
        context.waitTicks(3);
        context.takeScreenshot("moving");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        final PutDatapoint moved = (PutDatapoint) take(context);
        expect("the id after a move", "1", moved.getDatapoint().getId());
        expect("where it looks after a move", List.of(160F, 5F), List.of(moved.getDatapoint().getYaw(), moved.getDatapoint().getPitch()));
        expect("the properties after a move", Map.of("name", "Ada", "old", "kept"), moved.getDatapoint().getProperties());
        send.accept(new DatapointAnswer(moved.getRequest(), "Someone else deleted it.", null));
        context.waitForScreen(DatapointScreen.class);
        press(context, "Delete");
        expect("one click on delete", List.of(), List.copyOf(received));
        press(context, "Really delete");
        expect("the deletion", new RemoveDatapoint("1"), take(context));

        // The corner of a long path inside an area
        send.accept(new DatapointRemoved("1"));
        send.accept(new Datapoints(true, List.of(), List.of(datapoint("area", "peace", Shape.BOX, Map.of(), at, -4, -1, -4, 4, 4, 8),
                datapoint("way", "route", Shape.PATH, Map.of("id", "docks"), at, 0, 1, 4, 30, 1, 30))));
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        expect("what was aimed at", "Path", context.computeOnClient(client -> client.gui.screen().getTitle().getString()));
        press(context, "Cancel");
        send.accept(new Datapoints(true, List.of(), List.of()));

        // A path takes as many points as someone wants
        context.getInput().pressKey(InputConstants.KEY_5);
        context.waitForScreen(TypeScreen.class);
        clickType(context, "Route");
        context.runOnClient(client -> client.player.setXRot(40));
        context.waitTicks(3);
        for (int point = 0; point < 3; point++) {
            final float turn = point * 20;
            context.runOnClient(client -> client.player.setYRot(turn));
            context.waitTicks(2);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
        }
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        context.takeScreenshot("bar-path");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        final PutDatapoint route = (PutDatapoint) take(context);
        expect("which way each stop faces", List.of(0F, 20F), route.getDatapoint().getPositions().stream().map(Datapoint.Position::getYaw).toList());
        expect("looking straight ahead", List.of(0F, 0F), route.getDatapoint().getPositions().stream().map(Datapoint.Position::getPitch).toList());
        send.accept(new DatapointAnswer(route.getRequest(), null, null));
        context.waitFor(client -> client.gui.screen() == null);

        final Datapoint walk = datapoint("walk", "route", Shape.PATH, Map.of("id", "market"), at, -3, 0, 6, 0, 0, 8, 3, 0, 5);
        final List<Datapoint.Position> stops = IntStream.range(0, 3).mapToObj(index -> {
            final Datapoint.Position stop = walk.getPositions().get(index);
            return new Datapoint.Position(stop.getX(), stop.getY(), stop.getZ(), 90 + index * 90, 0);
        }).toList();
        final Datapoint turning = new Datapoint(walk.getId(), walk.getType(), walk.getName(), Shape.PATH, stops, 0, 0, walk.getProperties());
        send.accept(new Datapoints(true, List.of(), List.of(turning)));
        context.runOnClient(client -> {
            client.player.setYRot(0);
            client.player.setXRot(12);
        });
        context.waitTicks(5);
        context.takeScreenshot("route-directions");

        useTools(context, send, at);
        placeModels(context, send, at);
        seeGrounds(context, server, send, at);
        turnProps(context, send, at);
        structures(context, send, at);

        context.getInput().pressKey(InputConstants.KEY_B);
        context.waitTicks(3);
        context.takeScreenshot("bar-off");
        expect("the slot of the hotbar", slot, context.<Integer, RuntimeException>computeOnClient(client -> client.player.getInventory().getSelectedSlot()));
        context.runOnClient(client -> {
            client.player.setYRot(0);
            client.player.setXRot(0);
        });
        send.accept(new Datapoints(true, List.of(), List.of()));
        context.waitTicks(2);
    }

    /** Copying, the list and the tools beside the bar. */
    private void useTools(ClientGameTestContext context, Consumer<Object> send, int[] at) {
        final Datapoint route = datapoint("way", "route", Shape.PATH, Map.of("id", "docks", "mood", "calm"), at, 0, 1, 4, 3, 1, 9);
        send.accept(new Datapoints(true, List.of("arrival", "route"), List.of(route, datapoint("ada", "npc", Shape.PERSPECTIVE, Map.of("name", "Ada"), at, 5, 0, 5),
                datapoint("tovan", "npc", Shape.POINT, Map.of("name", "Tovan"), at, 30, 0, 5), datapoint("note", null, Shape.POINT, Map.of(), at, 2, 0, 3))));
        context.runOnClient(client -> {
            client.player.setYRot(0);
            client.player.setXRot(10);
        });
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
        context.waitTicks(3);
        context.takeScreenshot("copied");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        final PutDatapoint copy = (PutDatapoint) take(context);
        expect("the type of the copy", "route", copy.getDatapoint().getType());
        expect("the properties of the copy", Map.of("mood", "calm"), copy.getDatapoint().getProperties());
        send.accept(new DatapointAnswer(copy.getRequest(), null, null));
        context.waitFor(client -> client.gui.screen() == null);

        context.getInput().pressKey(InputConstants.KEY_C);
        context.waitForScreen(DatapointsScreen.class);
        context.waitTicks(3);
        expect("the types, with what is missing", List.of("Arrival", "All", "NPC", "Route", "No type"), lines(context));
        expect("what is on the map", Set.of("way", "ada", "tovan", "note"), onMap(context).keySet());
        context.takeScreenshot("list");
        final int[] row = context.computeOnClient(client -> rows(client).filter(line -> line.getNarration().getString().equals("NPC")).map(line -> new int[]{line.getX() + 5, line.getY() + 5}).findFirst().orElseThrow());
        context.runOnClient(client -> {
            client.gui.screen().mouseClicked(mouse(row, InputConstants.MOUSE_BUTTON_LEFT), false);
            client.gui.screen().mouseReleased(mouse(row, InputConstants.MOUSE_BUTTON_LEFT));
        });
        expect("a type alone", Set.of("ada", "tovan"), onMap(context).keySet());
        context.getInput().typeChars("tov");
        context.waitTicks(2);
        expect("typing after a click on a type", Set.of("tovan"), onMap(context).keySet());
        search(context, "arr");
        expect("a search for what is missing", List.of("Arrival"), lines(context));
        search(context, "");
        expect("the types beside it", List.of("Arrival", "All", "NPC", "Route", "No type"), lines(context));

        final int[] ada = onMap(context).get("ada");
        final int[] tovan = onMap(context).get("tovan");
        context.runOnClient(client -> client.gui.screen().mouseScrolled(ada[0], ada[1], 0, 1));
        expect("what is under the mouse after scrolling", true, near(ada, onMap(context).get("ada"), 0, 0));
        expect("what is beside it", true, onMap(context).get("tovan")[0] > tovan[0] + 2);
        context.runOnClient(client -> {
            client.gui.screen().mouseClicked(mouse(ada, InputConstants.MOUSE_BUTTON_LEFT), false);
            client.gui.screen().mouseDragged(mouse(new int[]{ada[0] - 20, ada[1] + 30}, InputConstants.MOUSE_BUTTON_LEFT), -20, 30);
            client.gui.screen().mouseReleased(mouse(new int[]{ada[0] - 20, ada[1] + 30}, InputConstants.MOUSE_BUTTON_LEFT));
        });
        expect("the map after dragging", true, near(ada, onMap(context).get("ada"), -20, 30));
        expect("what dragging sends", List.of(), List.copyOf(received));
        final int[] stood = onMap(context).get("ada");
        send.accept(new DatapointChanged(datapoint("ada", "npc", Shape.PERSPECTIVE, Map.of("name", "Ada"), at, 5, 0, 9)));
        context.waitTicks(3);
        expect("where someone else moved it", true, onMap(context).get("ada")[1] > stood[1] + 3);
        clickMap(context, "ada", InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        press(context, "Cancel");
        context.waitTicks(2);
        context.getInput().pressKey(InputConstants.KEY_C);
        context.waitForScreen(DatapointsScreen.class);
        clickMap(context, "ada", InputConstants.MOUSE_BUTTON_LEFT);
        expect("where a click on the map goes", new GoTo("ada"), take(context));

        context.getInput().pressKey(InputConstants.KEY_C);
        context.waitForScreen(DatapointsScreen.class);
        context.getInput().typeChars("calm");
        context.waitTicks(3);
        expect("a search for a value", List.of("Route: docks"), lines(context));
        expect("a search on the map", Set.of("way"), onMap(context).keySet());
        context.takeScreenshot("list-search");
        clickLine(context, "Route: docks");
        expect("where to go", new GoTo("way"), take(context));

        // Nobody has been near the last one
        send.accept(new Datapoints(true, List.of("arrival"), List.of(datapoint("low", "npc", Shape.POINT, Map.of("name", "Low"), at, 5, 0, 5),
                datapoint("high", "npc", Shape.POINT, Map.of("name", "High"), at, 5, 9, 5), datapoint("far", "npc", Shape.POINT, Map.of("name", "Far"), at, 2000, 0, 5))));
        context.waitTicks(2);
        context.getInput().pressKey(InputConstants.KEY_C);
        context.waitForScreen(DatapointsScreen.class);
        expect("a datapoint where nothing is loaded", true, onMap(context).containsKey("far"));
        clickMap(context, onMap(context).containsKey("low") ? "low" : "high", InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        expect("those above each other", Set.of("Back", "NPC: Low", "NPC: High"), Set.copyOf(lines(context)));
        context.takeScreenshot("list-above");
        clickLine(context, "NPC: High");
        expect("the one that was picked", new GoTo("high"), take(context));
        expect("anything else", List.of(), List.copyOf(received));

        context.getInput().pressKey(InputConstants.KEY_C);
        context.waitForScreen(DatapointsScreen.class);
        clickLine(context, "Arrival");
        expect("the screen after Place", null, context.computeOnClient(client -> client.gui.screen()));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        final PutDatapoint arrival = (PutDatapoint) take(context);
        expect("whether it looks the way the builder does", true, context.<Boolean, RuntimeException>computeOnClient(client -> client.player.getYRot() == arrival.getDatapoint().getYaw()));
        expect("the type that was needed", "arrival", arrival.getDatapoint().getType());
        send.accept(new DatapointAnswer(arrival.getRequest(), null, null));
        context.waitFor(client -> client.gui.screen() == null);

        context.getInput().pressKey(InputConstants.KEY_Z);
        expect("the middle of the floor", new Center(false), take(context));
        context.getInput().pressKey(InputConstants.KEY_X);
        expect("the middle of the block", new Center(true), take(context));
        context.getInput().pressKey(InputConstants.KEY_N);
        expect("noclip", new Noclip(true), take(context));
        expect("noclip before the server says so", false, context.<Boolean, RuntimeException>computeOnClient(client -> client.player.noPhysics));
        send.accept(new Noclip(true));
        context.waitTicks(5);
        expect("noclip", true, context.<Boolean, RuntimeException>computeOnClient(client -> client.player.noPhysics));
        context.takeScreenshot("noclip");
        context.getInput().pressKey(InputConstants.KEY_N);
        expect("noclip off", new Noclip(false), take(context));
        send.accept(new Noclip(false));
        context.waitTicks(5);
        expect("collisions", false, context.<Boolean, RuntimeException>computeOnClient(client -> client.player.noPhysics));
    }

    /** What the game places at a datapoint, turned the way that the datapoint faces. */
    private void structures(ClientGameTestContext context, Consumer<Object> send, int[] at) {
        send.accept(new DatapointTypeList(List.of(
                DatapointType.builder().id("berth").name("Ship berth").group("Ships").shape(Shape.PERSPECTIVE)
                        .property(DatapointProperty.of("structure", DatapointProperty.Kind.STRUCTURE, "Ship", "Which ship").withStructure("ships/*")).build(),
                DatapointType.builder().id("upgrade").name("Upgrade spot").group("Camps").shape(Shape.PERSPECTIVE).unturned(true)
                        .property(DatapointProperty.of("structure", DatapointProperty.Kind.STRUCTURE, "Upgrade", "Whose build").withStructure("ships/*")).build())));
        final Datapoint north = datapoint("north", "berth", Shape.PERSPECTIVE, Map.of("structure", "hut"), at, -6, 0, 9);
        send.accept(new Datapoints(true, List.of(), List.of(north, turned(datapoint("east", "berth", Shape.PERSPECTIVE, Map.of("structure", "hut"), at, 0, 0, 9), 90),
                turned(datapoint("fixed", "upgrade", Shape.PERSPECTIVE, Map.of("structure", "hut"), at, 6, 0, 9), 90),
                datapoint("empty", "berth", Shape.PERSPECTIVE, Map.of(), at, 3, 0, 5))));
        context.waitTicks(5);
        expect("the blocks asked for once", new FindStructureBlocks("ships/hut"), take(context));
        // A floor with walls on two sides, a chest, a window and stairs at the front
        final List<String> palette = List.of("minecraft:oak_planks", "minecraft:cobblestone", "minecraft:chest[facing=south]", "minecraft:light_blue_stained_glass",
                "minecraft:oak_stairs[facing=north]", "minecraft:oak_leaves[persistent=true]", "minecraft:no_such_block", "minecraft:bell[attachment=floor,facing=north]");
        final short[] blocks = new short[5 * 4 * 5];
        for (int side = 0; side < 5; side++) {
            for (int depth = 0; depth < 4; depth++) {
                blocks[side + 5 * depth] = 1;
            }
            blocks[side + 5 * 4] = (short) (side == 2 ? 5 : 0);
            for (int height = 1; height < 4; height++) {
                blocks[side + 5 * 5 * height] = (short) (side == 2 && height == 2 ? 4 : 2);
            }
        }
        blocks[2 + 5 * (1 + 5)] = 3;
        blocks[5 * (1 + 5)] = 6;
        blocks[4 + 5 * (1 + 5)] = 7;
        blocks[4 + 5 * (2 + 5)] = 8;
        send.accept(new StructureBlocks("ships/hut", 5, 4, 5, 2, 0, 2, 0, palette, StructureBlocks.pack(blocks)));
        // One that nobody asked for, and one that is broken
        send.accept(new StructureBlocks("ships/other", 1, 1, 1, 0, 0, 0, 0, palette, StructureBlocks.pack(new short[]{1})));
        context.waitTicks(5);
        context.takeScreenshot("structures");
        context.getInput().pressKey(InputConstants.KEY_J);
        context.waitTicks(3);
        context.takeScreenshot("structures-hidden");
        context.getInput().pressKey(InputConstants.KEY_J);
        send.accept(new StructureBlocks("ships/hut", 500, 400, 5, 2, 0, 2, 0, palette, "broken"));
        context.waitTicks(3);
        expect("nothing else asked for", List.of(), List.copyOf(received));
        send.accept(new Datapoints(true, List.of(), List.of()));
        context.waitTicks(3);
    }

    /** Making models of one prop and of all that can be one. */
    private void turnProps(ClientGameTestContext context, Consumer<Object> send, int[] at) {
        send.accept(new Datapoints(true, List.of(), List.of(datapoint("barrel", Datapoint.PROP, Shape.PERSPECTIVE, Map.of("model", "barrel", "size", "2"), at, 0, 0, 4),
                datapoint("bench", Datapoint.PROP, Shape.PERSPECTIVE, Map.of("model", "bench"), at, 6, 0, 4),
                datapoint("board", Datapoint.PROP, Shape.PERSPECTIVE, Map.of("model", "board", "name", "Notices"), at, -6, 0, 4))));
        context.getInput().pressKey(InputConstants.KEY_2);
        context.waitForScreen(TypeScreen.class);
        press(context, "Back");
        context.waitTicks(5);
        context.takeScreenshot("props");
        context.getInput().pressKey(InputConstants.KEY_H);
        expect("the models out of the way", new HideModels(true), take(context));
        context.waitTicks(3);
        context.takeScreenshot("props-hidden");
        context.getInput().pressKey(InputConstants.KEY_H);
        expect("the models back", new HideModels(false), take(context));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("prop-form");
        // What isn't saved yet would be lost
        typeInto(context, 0, "3");
        expect("the button for a prop that changed", false, context.<Boolean, RuntimeException>computeOnClient(client -> fields(client)
                .filter(field -> field.getMessage().getString().equals("Turn into a model")).findAny().orElseThrow().active));
        press(context, "Cancel");
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        context.waitTicks(3);
        pressInForm(context, "Turn into a model");
        expect("one prop", new TurnIntoModels("barrel"), take(context));

        context.getInput().pressKey(InputConstants.KEY_C);
        context.waitForScreen(DatapointsScreen.class);
        context.waitTicks(3);
        clickLine(context, "Prop");
        context.takeScreenshot("props-list");
        press(context, "Turn 2 props into models");
        expect("one click on all", List.of(), List.copyOf(received));
        press(context, "Really turn them");
        expect("all props", new TurnIntoModels(null), take(context));
        send.accept(new Datapoints(true, List.of(), List.of()));
        context.waitTicks(3);
    }

    /** Boxes, arrows and names on bright, dark and green ground, with models among them. */
    private static void seeGrounds(ClientGameTestContext context, TestDedicatedServerContext server, Consumer<Object> send, int[] at) {
        final List<String> grounds = List.of("snow_block", "black_concrete", "lime_concrete");
        final List<Datapoint> marks = new ArrayList<>();
        for (int index = 0; index < grounds.size(); index++) {
            final int left = 10 - 7 * index;
            server.runCommand("fill %d %d %d %d %d %d minecraft:%s".formatted(at[0] + left - 6, at[1] - 1, at[2] + 4, at[0] + left, at[1] - 1, at[2] + 13, grounds.get(index)));
            server.runCommand("fill %d %d %d %d %d %d minecraft:%s".formatted(at[0] + left - 6, at[1], at[2] + 13, at[0] + left, at[1] + 5, at[2] + 13, grounds.get(index)));
            marks.addAll(List.of(datapoint("arrival" + index, "arrival", Shape.PERSPECTIVE, Map.of(), at, left - 1, 0, 9),
                    datapoint("flame" + index, "flame", Shape.POINT, Map.of(), at, left - 3, 0.2, 7),
                    datapoint("sign" + index, Datapoint.MODEL, Shape.PERSPECTIVE, Map.of("model", "sign"), at, left - 5, 0, 9),
                    datapoint("docks" + index, "route", Shape.PATH, Map.of("id", "docks"), at, left - 1, 2.5, 12, left - 5, 2.5, 12)));
        }
        context.runOnClient(client -> client.player.setXRot(15));
        send.accept(new Datapoints(true, List.of(), marks));
        context.waitTicks(20);
        context.takeScreenshot("datapoints-grounds");
        // The same ground from above, with a pond, a hill and an area
        server.runCommand("fill %d %d %d %d %d %d minecraft:water".formatted(at[0] - 20, at[1] - 1, at[2] - 12, at[0] - 9, at[1] - 1, at[2] - 3));
        for (int step = 0; step < 5; step++) {
            server.runCommand("fill %d %d %d %d %d %d minecraft:stone".formatted(at[0] + 4 + step, at[1] + step, at[2] - 14 + step, at[0] + 18 - step, at[1] + step, at[2] - 3 - step));
        }
        marks.add(datapoint("area", "peace", Shape.BOX, Map.of(), at, -22, -1, -14, 0, 6, 0));
        send.accept(new Datapoints(true, List.of("arrival", "route"), marks));
        context.waitTicks(20);
        expect("the colors from above", List.of(MapColor.SNOW, MapColor.WATER, MapColor.STONE, MapColor.GRASS).stream().map(color -> color.calculateARGBColor(
                color == MapColor.WATER ? MapColor.Brightness.HIGH : MapColor.Brightness.NORMAL)).toList(), context.computeOnClient(client -> {
                    final MapGround ground = new MapGround();
                    ground.refresh(client.level, client.player.blockPosition(), 4);
                    return Stream.of(new int[]{8, 8}, new int[]{-15, -6}, new int[]{11, -8}, new int[]{0, -20}).map(over -> {
                        final int x = at[0] + over[0];
                        final int z = at[2] + over[1];
                        return ground.chunk(x >> 4, z >> 4)[(z & 15) * 16 + (x & 15)];
                    }).toList();
                }));
        context.getInput().pressKey(InputConstants.KEY_C);
        context.waitForScreen(DatapointsScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("map");
        expect("whether an area is found at its edge", true, onMap(context).containsKey("area"));
        clickMap(context, "area", InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        press(context, "Cancel");
        context.waitTicks(2);
        server.runCommand("fill %d %d %d %d %d %d minecraft:grass_block".formatted(at[0] - 20, at[1] - 1, at[2] - 12, at[0] - 9, at[1] - 1, at[2] - 3));
        server.runCommand("fill %d %d %d %d %d %d minecraft:air".formatted(at[0] + 4, at[1], at[2] - 14, at[0] + 18, at[1] + 4, at[2] - 3));
        send.accept(new Datapoints(true, List.of(), List.of()));
        server.runCommand("fill %d %d %d %d %d %d minecraft:air".formatted(at[0] - 10, at[1], at[2] + 13, at[0] + 10, at[1] + 5, at[2] + 13));
        server.runCommand("fill %d %d %d %d %d %d minecraft:grass_block".formatted(at[0] - 10, at[1] - 1, at[2] + 4, at[0] + 10, at[1] - 1, at[2] + 13));
    }

    /** Choosing a model, turning and sizing it, placing two, and changing one that stands there. */
    private void placeModels(ClientGameTestContext context, Consumer<Object> send, int[] at) {
        send.accept(new Datapoints(true, List.of(), List.of(datapoint("lamp", Datapoint.MODEL, Shape.PERSPECTIVE, Map.of("model", "lamp", "size", "2"), at, 0, 0, 4))));
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        expect("the form of a model while another slot is chosen", null, context.computeOnClient(client -> client.gui.screen()));

        context.getInput().pressKey(InputConstants.KEY_6);
        browseModels(context, send);
        context.runOnClient(client -> client.player.setXRot(50));
        final Datapoint first = aimed(context);
        expect("the model that is aimed", Map.of("model", "sign", "animation", "swing"), first.getProperties());
        expect("a model that faces the player", 180F, first.getYaw());
        context.takeScreenshot("model-new");
        context.getInput().scroll(1);
        expect("a turn", 195F, aimed(context).getYaw());
        context.getInput().holdControl();
        context.getInput().scroll(1);
        final Datapoint larger = aimed(context);
        context.getInput().releaseControl();
        expect("a larger one", Map.of("model", "sign", "animation", "swing", "size", "1.1"), larger.getProperties());
        context.takeScreenshot("model-aimed");
        context.getInput().pressKey(InputConstants.KEY_F);
        context.waitForScreen(DatapointScreen.class);
        typeInto(context, 1, "5");
        final Datapoint fast = aimed(context);
        expect("the model in the hand while its form is open", "5", fast.getProperties().get("speed"));
        context.takeScreenshot("model-hand-form");
        press(context, "Done");
        for (int click = 0; click < 2; click++) {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            final PutDatapoint placed = (PutDatapoint) take(context);
            expect("what is placed", fast, placed.getDatapoint());
            if (click == 0) {
                send.accept(new DatapointAnswer(placed.getRequest(), "Too fast", "speed"));
                context.waitForScreen(DatapointScreen.class);
                expect("an empty hand while what was in it is wrong", null, aimed(context));
                typeInto(context, 1, "4");
                press(context, "Save");
                final PutDatapoint corrected = (PutDatapoint) take(context);
                expect("the corrected speed", "54", corrected.getDatapoint().getProperties().get("speed"));
                fast.getProperties().put("speed", "54");
                send.accept(new DatapointAnswer(corrected.getRequest(), null, null));
                context.waitTicks(5);
                received.clear();
                continue;
            }
            send.accept(new DatapointAnswer(placed.getRequest(), null, null));
            context.waitTicks(3);
        }
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        expect("an empty hand", null, aimed(context));

        context.runOnClient(client -> client.player.setXRot(10));
        context.waitTicks(3);
        context.takeScreenshot("model-marked");
        context.getInput().holdControl();
        context.getInput().scroll(1);
        context.getInput().scroll(1);
        final PutDatapoint resized = (PutDatapoint) take(context);
        expect("the placed model that is scrolled at", "lamp", resized.getDatapoint().getId());
        // The first step can have gone on its own
        final PutDatapoint last = "3.0".equals(resized.getDatapoint().getProperties().get("size")) ? resized : (PutDatapoint) take(context);
        expect("its size after two steps", "3.0", last.getDatapoint().getProperties().get("size"));
        context.takeScreenshot("model-resized");
        context.getInput().releaseControl();
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
        final Datapoint copy = aimed(context);
        expect("the copy of a model", Map.of("model", "lamp", "size", "2"), copy.getProperties());
        expect("the turn of the copy", 160F, copy.getYaw());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        expect("an empty hand after the copy", null, aimed(context));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        context.waitTicks(3);
        context.takeScreenshot("model-form");
        pressInForm(context, "Animation");
        expect("the animations of a placed one", new FindAnimations("lamp"), take(context));
        send.accept(new ModelAnimations("lamp", List.of("flicker", "swing")));
        context.waitTicks(5);
        expect("the animations to pick from", List.of("flicker", "swing"), lines(context));
        clickLine(context, "flicker");
        context.waitForScreen(DatapointScreen.class);
        context.takeScreenshot("model-form-animation");
        press(context, "Move");
        expect("the size of the model that moves", "2", aimed(context).getProperties().get("size"));
        context.getInput().holdControl();
        for (int step = 0; step < 4; step++) {
            context.getInput().scroll(step < 2 ? -1 : 1);
        }
        expect("a size that went down and up again", "2.0", aimed(context).getProperties().get("size"));
        context.getInput().releaseControl();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        expect("an empty hand after changing its mind", null, aimed(context));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitForScreen(DatapointScreen.class);
        press(context, "Move");
        expect("the model that moves", "lamp", aimed(context).getId());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        final PutDatapoint moved = (PutDatapoint) take(context);
        expect("the id of the model that moved", "lamp", moved.getDatapoint().getId());
        send.accept(new DatapointAnswer(moved.getRequest(), null, null));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        expect("an empty hand after a move, and no removal by a double click", null, aimed(context));
        context.waitTicks(10);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        expect("the model that goes", new RemoveDatapoint("lamp"), take(context));
        send.accept(new Datapoints(true, List.of(), List.of()));
        context.waitTicks(3);
    }

    /** Goes through the list of models, tries an animation and takes one. */
    private void browseModels(ClientGameTestContext context, Consumer<Object> send) {
        context.waitForScreen(ModelScreen.class);
        expect("the search for models", new FindChoices(Datapoint.MODEL, "model", ""), take(context));
        send.accept(new Choices(Datapoint.MODEL, "model", "", 3, List.of("bench", "lamp", "sign")));
        expect("the animations of the first one", new FindAnimations("lamp"), take(context));
        send.accept(new ModelAnimations("lamp", List.of()));
        final AimModel lamp = shown(context);
        expect("the models, with those of this build first", List.of("lamp", "bench", "sign"), lines(context));
        expect("the first one", Map.of("model", "lamp"), lamp.getModel().getProperties());
        if (lamp.getRoom() <= 0) {
            throw new AssertionError("It would be placed instead of looked at");
        }
        context.takeScreenshot("models");

        // Through the list with the keys, faster than the server answers
        for (int step = 0; step < 4; step++) {
            context.getInput().pressKey(InputConstants.KEY_DOWN);
        }
        context.waitTicks(3);
        final List<Object> sent = List.copyOf(received);
        expect("the models on the way", List.of(new FindAnimations("bench"), new FindAnimations("sign")), sent.stream().filter(FindAnimations.class::isInstance).toList());
        send.accept(new ModelAnimations("bench", List.of("late")));
        send.accept(new ModelAnimations("sign", List.of("idle", "swing")));
        context.waitTicks(5);
        received.clear();
        expect("the models and the animations of the last one", List.of("lamp", "bench", "sign", "idle", "swing"), lines(context));
        clickLine(context, "swing");
        final AimModel swinging = shown(context);
        expect("a model that plays an animation", Map.of("model", "sign", "animation", "swing"), swinging.getModel().getProperties());
        context.takeScreenshot("models-animation");
        final int[] beside = context.computeOnClient(client -> new int[]{client.getWindow().getScreenWidth() * 3 / 4, client.getWindow().getScreenHeight() / 2});
        context.getInput().setCursorPos(beside[0], beside[1]);
        context.getInput().scroll(1);
        expect("the size it is taken in", Map.of("model", "sign", "animation", "swing", "size", "1.1"), shown(context).getModel().getProperties());
        context.takeScreenshot("models-size");

        // Every name is here already, so a search asks the server for nothing but the animations
        context.runOnClient(client -> client.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).forEach(field -> field.setValue("be")));
        expect("what a search finds", List.of("bench"), lines(context));
        expect("the animations of what a search finds", new FindAnimations("bench"), take(context));
        expect("what a search shows", Map.of("model", "bench"), shown(context).getModel().getProperties());
        context.runOnClient(client -> client.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).forEach(field -> {
            field.setValue("la");
            field.setValue("be");
        }));
        context.waitTicks(3);
        expect("one request for two models in a tick", List.of(new FindAnimations("bench")), received.stream().filter(FindAnimations.class::isInstance).toList());
        context.runOnClient(client -> client.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).forEach(field -> field.setValue("si")));
        context.runOnClient(client -> client.gui.screen().onClose());
        expect("nothing after the list closed", null, shown(context).getModel());

        context.getInput().pressKey(InputConstants.KEY_6);
        context.waitForScreen(ModelScreen.class);
        expect("the search after opening it again", new FindChoices(Datapoint.MODEL, "model", ""), take(context));
        send.accept(new Choices(Datapoint.MODEL, "model", "", 3, List.of("bench", "lamp", "sign")));
        send.accept(new ModelAnimations("sign", List.of("idle", "swing")));
        context.waitTicks(5);
        received.clear();
        seeAllModels(context, send);
        send.accept(new ModelAnimations("sign", List.of("idle", "swing")));
        context.waitTicks(5);
        clickLine(context, "swing");
        press(context, "Place");
        received.clear();
    }

    /** Goes to the grid of all models, sets one up beside it and places that. */
    private void seeAllModels(ClientGameTestContext context, Consumer<Object> send) {
        press(context, "See all");
        context.waitForScreen(ModelsScreen.class);
        context.waitTicks(5);
        expect("what the grid asks for", List.of(new FindEffects(), new FindModelMotion("bench", null), new FindModelMotion("lamp", null), new FindModelMotion("sign", null)),
                List.copyOf(received).stream().filter(message -> !(message instanceof AimModel)).toList());
        received.clear();
        final float[] still = {0, 0.5F, 0, 0, 0, 0, 1, 1, 1, 1};
        send.accept(new ModelMotion("lamp", null, 0, 1, List.of("post"), ModelMotion.pack(still)));
        send.accept(new ModelMotion("bench", null, 0, 1, List.of("seat"), ModelMotion.pack(still)));
        send.accept(swinging(null));
        // Broken ones, which any server can send
        send.accept(new ModelMotion("sign", "swing", 1, 1 << 30, List.of("board"), "none"));
        send.accept(new ModelMotion(null, null, -1, 0, null, null));
        context.waitTicks(5);
        expect("every model", List.of("bench", "lamp", "sign"), models(context));
        context.takeScreenshot("all-models-with-effects");
        send.accept(new Effects(List.of("bench")));
        context.waitTicks(3);
        expect("the models that aren't effects", List.of("lamp", "sign"), models(context));

        expect("a model that moves", false, sameCells(context, 1));
        expect("a model without an animation", true, sameCells(context, 0));
        press(context, "Pause animations");
        context.waitTicks(3);
        expect("a model whose animation is paused", true, sameCells(context, 1));
        press(context, "Pause animations");

        final int wide = context.computeOnClient(client -> models(client).getWidth());
        context.runOnClient(client -> {
            final ModelGrid grid = models(client);
            grid.mouseClicked(mouse(new int[]{grid.screenX(1) + 9, grid.screenY(1) + 9}, InputConstants.MOUSE_BUTTON_LEFT), false);
        });
        final List<Integer> widths = new ArrayList<>();
        for (int tick = 0; tick < 12; tick++) {
            context.waitTicks(1);
            widths.add(context.computeOnClient(client -> models(client).getWidth()));
        }
        final int narrow = widths.getLast();
        if (narrow >= wide || widths.stream().noneMatch(width -> width > narrow && width < wide) || !widths.equals(widths.stream().sorted(Comparator.reverseOrder()).toList())) {
            throw new AssertionError("It went from " + wide + " to " + widths);
        }
        context.takeScreenshot("all-models-one");

        press(context, "Animation");
        context.waitForScreen(PickScreen.class);
        context.waitTicks(3);
        clickLine(context, "swing");
        context.waitForScreen(ModelsScreen.class);
        expect("how another animation moves", new FindModelMotion("sign", "swing"), take(context));
        send.accept(swinging("swing"));
        press(context, "Colour");
        context.waitForScreen(PickScreen.class);
        context.waitTicks(3);
        clickLine(context, "red");
        context.waitForScreen(ModelsScreen.class);
        for (String property : List.of("Speed", "Size")) {
            context.runOnClient(client -> {
                final FactorSlider slider = client.gui.screen().children().stream().filter(FactorSlider.class::isInstance).map(FactorSlider.class::cast)
                        .filter(found -> found.getName().getString().equals(property)).findAny().orElseThrow();
                slider.onClick(mouse(new int[]{slider.getX() + slider.getWidth() * 3 / 4, slider.getY() + 5}, InputConstants.MOUSE_BUTTON_LEFT), false);
            });
        }
        context.waitTicks(3);
        context.takeScreenshot("all-models-set");
        received.clear();
        press(context, "Place");
        expect("what is in the hand", Map.of("model", "sign", "animation", "swing", "color", "red", "speed", "3.3", "size", "4.2"), aimed(context).getProperties());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        received.clear();
        context.getInput().pressKey(InputConstants.KEY_6);
        context.waitForScreen(ModelScreen.class);
        send.accept(new Choices(Datapoint.MODEL, "model", "", 3, List.of("bench", "lamp", "sign")));
        context.waitTicks(3);
    }

    /** A board that goes around. */
    private static ModelMotion swinging(String animation) {
        final int moments = 8;
        final float[] numbers = new float[ModelMotion.NUMBERS * moments];
        for (int moment = 0; moment < moments; moment++) {
            final double half = Math.PI * moment / moments;
            final float[] place = {0, 1, 0, 0, (float) Math.sin(half), 0, (float) Math.cos(half), 1, 1, 1};
            for (int number = 0; number < place.length; number++) {
                numbers[number * moments + moment] = place[number];
            }
        }
        return new ModelMotion("sign", animation, 2, moments, List.of("board"), ModelMotion.pack(numbers));
    }

    private static ModelGrid models(Minecraft client) {
        return client.gui.screen().children().stream().filter(ModelGrid.class::isInstance).map(ModelGrid.class::cast).findAny().orElseThrow();
    }

    private static List<String> models(ClientGameTestContext context) {
        return context.computeOnClient(client -> models(client).getModels());
    }

    /** Whether a cell of the grid looks the same a moment later. */
    private static boolean sameCells(ClientGameTestContext context, int index) {
        final int[] cell = context.computeOnClient(client -> {
            final int scale = client.getWindow().getGuiScale();
            return new int[]{(models(client).screenX(index) + 2) * scale, (models(client).screenY(index) + 2) * scale, 34 * scale};
        });
        final List<Integer> looks = new ArrayList<>();
        for (int look = 0; look < 2; look++) {
            try {
                looks.add(Arrays.hashCode(ImageIO.read(context.takeScreenshot("cell-" + index).toFile()).getRGB(cell[0], cell[1], cell[2], cell[2], null, 0, cell[2])));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            context.waitTicks(7);
        }
        return looks.getFirst().equals(looks.getLast());
    }

    private AimModel shown(ClientGameTestContext context) {
        context.waitTicks(5);
        AimModel last = null;
        while (!received.isEmpty()) {
            if (take(context) instanceof AimModel aim) {
                last = aim;
            }
        }
        return last;
    }

    /** What the server shows once the player holds still. */
    private Datapoint aimed(ClientGameTestContext context) {
        context.waitTicks(5);
        AimModel last = (AimModel) take(context);
        while (!received.isEmpty()) {
            last = (AimModel) take(context);
        }
        return last.getModel();
    }

    /** What can be picked. */
    private static List<String> lines(ClientGameTestContext context) {
        return context.computeOnClient(client -> rows(client).map(row -> row.getNarration().getString()).toList());
    }

    private static Stream<? extends IronList<?>.Row> rows(Minecraft client) {
        return client.gui.screen().children().stream().filter(IronList.class::isInstance).flatMap(list -> ((IronList<?>) list).children().stream()).filter(IronList.Row::isUsable);
    }

    /** Where the mouse finds each datapoint on the map. */
    private static Map<String, int[]> onMap(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            final DatapointMap map = client.gui.screen().children().stream().filter(DatapointMap.class::isInstance).map(DatapointMap.class::cast).findFirst().orElseThrow();
            final Map<String, List<int[]>> found = new HashMap<>();
            for (int x = map.getX(); x < map.getRight(); x++) {
                for (int y = map.getY(); y < map.getBottom(); y++) {
                    final List<Datapoint> under = map.at(x, y);
                    if (!under.isEmpty()) {
                        found.computeIfAbsent(under.getFirst().getId(), id -> new ArrayList<>()).add(new int[]{x, y});
                    }
                }
            }
            return found.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().get(entry.getValue().size() / 2)));
        });
    }

    private static void search(ClientGameTestContext context, String text) {
        context.runOnClient(client -> client.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow().setValue(text));
    }

    private static boolean near(int[] before, int[] after, int overX, int overY) {
        return Math.abs(before[0] + overX - after[0]) <= 2 && Math.abs(before[1] + overY - after[1]) <= 2;
    }

    private static MouseButtonEvent mouse(int[] at, int button) {
        return new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(button, 0));
    }

    private static void clickMap(ClientGameTestContext context, String id, int button) {
        final int[] at = onMap(context).get(id);
        context.runOnClient(client -> {
            final Screen screen = client.gui.screen();
            screen.mouseClicked(mouse(at, button), false);
            screen.mouseReleased(mouse(at, button));
        });
    }

    private static List<String> types(ClientGameTestContext context) {
        return context.computeOnClient(client -> cells(client).map(TypeGrid.Cell::getName).toList());
    }

    private static Stream<TypeGrid.Cell> cells(Minecraft client) {
        return client.gui.screen().children().stream().filter(TypeGrid.class::isInstance).map(TypeGrid.class::cast).flatMap(grid -> grid.getCells().stream());
    }

    private static void clickType(ClientGameTestContext context, String name) {
        context.runOnClient(client -> {
            final TypeGrid grid = client.gui.screen().children().stream().filter(TypeGrid.class::isInstance).map(TypeGrid.class::cast).findAny().orElseThrow();
            final TypeGrid.Cell cell = cells(client).filter(one -> one.getName().equals(name)).findAny().orElseThrow();
            client.gui.screen().mouseClicked(new MouseButtonEvent(grid.getX() + cell.getX() + 5, grid.getY() + cell.getY() + 5,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
        context.waitTicks(3);
    }

    private static void clickLine(ClientGameTestContext context, String name) {
        context.runOnClient(client -> rows(client).filter(row -> row.getNarration().getString().equals(name)).findFirst().orElseThrow().use());
        context.waitTicks(3);
    }

    private static Stream<AbstractWidget> fields(Minecraft client) {
        return client.gui.screen().children().stream().filter(DatapointForm.class::isInstance).map(DatapointForm.class::cast)
                .flatMap(form -> form.children().stream()).flatMap(row -> row.children().stream()).map(AbstractWidget.class::cast);
    }

    private static void pressInForm(ClientGameTestContext context, String label) {
        context.runOnClient(client -> fields(client).filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                .filter(button -> button.getMessage().getString().equals(label)).findFirst().orElseThrow()
                .onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)));
        context.waitTicks(3);
    }

    /** Clicks a text field and types. */
    private static void typeInto(ClientGameTestContext context, int index, String text) {
        final double[] at = context.computeOnClient(client -> {
            final AbstractWidget field = fields(client).filter(EditBox.class::isInstance).toList().get(index);
            final double scale = client.getWindow().getGuiScale();
            return new double[]{(field.getX() + 20) * scale, (field.getY() + 10) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().typeChars(text);
        context.waitTicks(3);
    }

    /** Faces the player when it faces somewhere. */
    private static Datapoint datapoint(String id, String type, Shape shape, Map<String, String> properties, int[] at, double... positions) {
        final List<Datapoint.Position> placed = IntStream.range(0, positions.length / 3).mapToObj(index -> new Datapoint.Position(
                at[0] + positions[index * 3] + 0.5, at[1] + positions[index * 3 + 1], at[2] + positions[index * 3 + 2] + 0.5)).toList();
        return new Datapoint(id, type, "spawn_" + id, shape, placed, 160, 5, properties);
    }

    private static Datapoint turned(Datapoint datapoint, float yaw) {
        return new Datapoint(datapoint.getId(), datapoint.getType(), datapoint.getName(), datapoint.getShape(), datapoint.getPositions(), yaw, 0, datapoint.getProperties());
    }

    /** What the server gets when a menu opens in a build, without the menu and the mod's own boxes. */
    private byte[] takePicture(ClientGameTestContext context, Consumer<Object> send) {
        context.runOnClient(client -> client.gui.setScreen(null));
        send.accept(new Visit(null, null));
        final int[] at = context.computeOnClient(client -> {
            client.player.setYRot(0);
            client.player.setXRot(20);
            return new int[]{client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ()};
        });
        send.accept(new DatapointTypeList(List.of(DatapointType.builder().id("peace").name("No fighting").group("Clans").shape(Shape.BOX).build())));
        send.accept(new Datapoints(true, List.of(), List.of(datapoint("all", "peace", Shape.BOX, Map.of(), at, -3, 0, 4, 3, 3, 8))));
        // Not more often than once in 5 seconds
        context.waitTicks(110);
        pictures.clear();
        context.getInput().pressKey(InputConstants.KEY_T);
        context.waitForScreen(ChatScreen.class);
        context.waitTicks(20);
        context.takeScreenshot("chat");
        expect("whether the boxes are back", false, WorldMarks.hidden);
        final BuildPicture picture = (BuildPicture) take(context, pictures);
        expect("the world of a picture", "minecraft:overworld", picture.getBuild());
        final byte[] jpeg = picture.bytes().orElseThrow();
        try {
            final BufferedImage image = ImageIO.read(new ByteArrayInputStream(jpeg));
            expect("the size of a picture", List.of(BuildPicture.WIDTH, BuildPicture.HEIGHT), List.of(image.getWidth(), image.getHeight()));
            Files.write(Path.of("screenshots", "picture.jpg"), jpeg);
            // The box is blue, and so is nothing else in the lower half
            expect("blue in the picture", 0L, IntStream.range(0, 320 * 60).map(index -> image.getRGB(index % 320, 120 + index / 320))
                    .filter(color -> ARGB.blue(color) > ARGB.green(color) + 40).count());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        context.runOnClient(client -> client.gui.setScreen(null));
        send.accept(new Datapoints(true, List.of(), List.of()));
        return jpeg;
    }

    /** Two hundred builds, of which the client only asks for the pages it shows. */
    private void useTheList(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        final Consumer<Object> send = message -> server.runOnServer(running ->
                ServerPlayNetworking.send(connection.getServerPlayer(), BuildPayload.of(message)));
        final byte[] picture = takePicture(context, send);
        send.accept(new OpenScreen(OpenScreen.BUILDS));
        expect("the first request", new FindBuilds("", 0), take(context));
        send.accept(page("", 0, 200));
        context.waitTicks(5);
        expect("the pictures that show", Set.of(new FindPicture("build-0"), new FindPicture("build-4"), new FindPicture("build-8")), Set.copyOf(pictures));
        List.of("build-0", "build-4").forEach(build -> send.accept(BuildPicture.of(build, 5, picture)));
        send.accept(BuildPicture.of("build-8", 5, new byte[]{(byte) 0xFF, (byte) 0xD8, 0, 0}));
        context.waitTicks(5);
        expect("pictures that are asked for once", 3, pictures.size());
        context.takeScreenshot("builds");
        expect("requests before scrolling", List.of(), List.copyOf(received));

        context.runOnClient(client -> grid(client).setScrollAmount(grid(client).maxScrollAmount()));
        expect("the request after scrolling down", new FindBuilds("", 150), take(context));
        send.accept(page("", 150, 200));
        context.waitTicks(5);
        context.takeScreenshot("builds-end");

        // A build went away meanwhile
        send.accept(page("", 150, 199));
        expect("the list from the start", new FindBuilds("", 0), take(context));
        send.accept(page("", 0, 199));
        expect("the page that was open", new FindBuilds("", 150), take(context));

        context.getInput().typeChars("a");
        expect("the search", new FindBuilds("a", 0), take(context));
        send.accept(page("", 0, 200));
        send.accept(new BuildPage("a", 0, 1, 0, 1, null, List.of(new BuildPage.Build("broken", null, false, false, 0))));
        send.accept(new BuildPage("a", 0, 0, 0, 0, null, List.of()));
        context.waitTicks(5);
        context.takeScreenshot("builds-none");
        expect("the first without a match", null, context.computeOnClient(client -> grid(client).first()));

        send.accept(new BuildPage("a", 0, 1, 0, 1, null, List.of(new BuildPage.Build("castle", List.of(), false, false, 0))));
        context.waitTicks(5);
        final double[] row = context.computeOnClient(client -> {
            final double scale = client.getWindow().getGuiScale();
            return new double[]{(grid(client).screenX(0) + 40) * scale, (grid(client).screenY(0) + 30) * scale};
        });
        context.getInput().setCursorPos(row[0], row[1]);
        context.waitTicks(3);
        context.takeScreenshot("builds-hover");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        expect("what a right click does", List.of(), List.copyOf(received));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        expect("the build that was clicked", new EnterBuild("castle"), take(context));

        send.accept(new OpenScreen(OpenScreen.BUILDS));
        take(context);
        send.accept(page("", 0, 40));
        context.waitTicks(5);
        context.getInput().pressKey(InputConstants.KEY_TAB);
        context.getInput().pressKey(InputConstants.KEY_RIGHT);
        context.getInput().pressKey(InputConstants.KEY_DOWN);
        context.getInput().pressKey(InputConstants.KEY_DOWN);
        context.waitTicks(3);
        context.takeScreenshot("builds-keys");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        expect("the build that the arrow keys came to", new EnterBuild("build-5"), take(context));
        send.accept(new OpenScreen(OpenScreen.BUILDS));
        take(context);
        send.accept(page("", 0, 40));
        context.waitTicks(5);
        press(context, "New build");
        press(context, "Create");
        expect("a build without a name", List.of(), List.copyOf(received));
        context.getInput().typeChars("New spawn");
        press(context, "This world");
        context.waitTicks(3);
        context.takeScreenshot("new-build");
        press(context, "A copy");
        expect("the builds to copy", new FindBuilds("", 0), take(context));
        send.accept(page("", 0, 40));
        context.waitTicks(5);
        context.takeScreenshot("build-to-copy");
        context.runOnClient(client -> client.gui.screen().mouseClicked(new MouseButtonEvent(
                grid(client).screenX(0) + 40, grid(client).screenY(0) + 30, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false));
        context.waitTicks(3);
        context.takeScreenshot("new-build-copy");
        press(context, "Create");
        expect("the new build", new CreateBuild("New spawn", "build-0"), take(context));
    }

    /** A file that is sent in parts, one the server refuses and one that can't be read. */
    private void upload(ClientGameTestContext context, TestDedicatedServerContext server, TestDedicatedServerConnection connection) {
        final Consumer<Object> send = message -> server.runOnServer(running ->
                ServerPlayNetworking.send(connection.getServerPlayer(), BuildPayload.of(message)));
        final byte[] ship = new byte[(int) UploadPart.MOST_AHEAD + 10];
        new Random(1).nextBytes(ship);
        final List<Path> files;
        try {
            final Path folder = Files.createTempDirectory("uploads");
            files = List.of(Files.write(folder.resolve("ship_v3.schem"), ship), Files.write(folder.resolve("arena.schem"), new byte[1]),
                    folder.resolve("gone.schem"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        send.accept(new OpenScreen(OpenScreen.UPLOADS));
        expect("the request for the uploads", new FindUploads(), take(context));
        send.accept(new Uploads(List.of(), true));
        context.waitTicks(5);
        context.takeScreenshot("uploads-none");
        send.accept(new Uploads(List.of(new Uploads.Upload("w", "spawn_final", Uploads.Upload.WORLD, 173_000_000),
                new Uploads.Upload("a", "tower", Uploads.Upload.SCHEMATIC, 1_300_000),
                new Uploads.Upload("b", "a gate with a very long name of 40 letters", Uploads.Upload.SCHEMATIC, 90_000)), true));
        context.runOnClient(client -> ((UploadsScreen) client.gui.screen()).pick(files));

        expect("the offer", new StartUpload(1, "ship_v3.schem", ship.length), take(context));
        context.waitTicks(10);
        expect("parts before the server answered", List.of(), List.copyOf(received));
        send.accept(new UploadStatus(1, UploadStatus.SENDING, 0, null));
        final ByteArrayOutputStream arrived = new ByteArrayOutputStream();
        while (arrived.size() < UploadPart.MOST_AHEAD) {
            arrived.writeBytes(((UploadPart) take(context)).getBytes());
        }
        context.waitTicks(10);
        expect("parts too far ahead", List.of(), List.copyOf(received));
        send.accept(new UploadStatus(1, UploadStatus.SENDING, 300_000, null));
        arrived.writeBytes(((UploadPart) take(context)).getBytes());
        expect("the file", true, Arrays.equals(ship, arrived.toByteArray()));
        context.waitTicks(3);
        context.takeScreenshot("uploads-sending");
        send.accept(new UploadStatus(1, UploadStatus.CHECKING, ship.length, null));
        send.accept(new UploadStatus(1, UploadStatus.DONE, ship.length, null));
        expect("the request for the new list", List.of(new FindUploads(), new StartUpload(2, "arena.schem", 1)),
                List.of(take(context), take(context)));
        send.accept(new UploadStatus(2, UploadStatus.REFUSED, 0, "From a newer Minecraft version"));
        context.waitTicks(5);
        context.getInput().setCursorPos(960, 640);
        context.waitTicks(3);
        context.takeScreenshot("uploads-refused");
        expect("what is sent after that", List.of(), List.copyOf(received));

        press(context, "Back");
        send.accept(new OpenScreen(OpenScreen.UPLOADS));
        take(context);
        send.accept(new Uploads(List.of(new Uploads.Upload("a", "tower", Uploads.Upload.SCHEMATIC, 1), new Uploads.Upload("b", null, null, 0)), true));
        send.accept(new Uploads(List.of(new Uploads.Upload("a", "tower", Uploads.Upload.SCHEMATIC, 1)), true));
        context.waitTicks(5);
        context.runOnClient(client -> {
            final IronList<?> rows = client.gui.screen().children().stream().filter(IronList.class::isInstance).map(widget -> (IronList<?>) widget)
                    .findAny().orElseThrow();
            // Below the two that failed
            client.gui.screen().mouseClicked(new MouseButtonEvent(rows.getX() + 60, rows.getY() + 2 * IronList.ROW + 12,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
        expect("the upload that was clicked", new LoadUpload("a"), take(context));

        uploadWorld(context, send);
        delete(context, send);
        editHere(context, send);
        publish(context, send);
        structures(context, send);
    }

    /** Two hundred plots around the player, who is at the first one. */
    private void structures(ClientGameTestContext context, Consumer<Object> send) {
        send.accept(new OpenScreen(OpenScreen.STRUCTURES));
        context.waitTicks(3);
        expect("a list without structures", null, context.computeOnClient(client -> client.gui.screen()));
        send.accept(plots(context, 8, null));
        context.waitTicks(10);
        context.takeScreenshot("plots");

        send.accept(new Structures("Camp structures", List.of("Buildings"), Collections.singletonList(null), true));
        send.accept(new OpenScreen(OpenScreen.STRUCTURES));
        expect("the request for the states", new FindStructures(), take(context));
        context.waitTicks(3);
        send.accept(plots(context, 8, "changed"));
        context.waitTicks(5);
        context.takeScreenshot("structures");
        hoverRow(context, 2);
        context.takeScreenshot("structures-no-model");
        press(context, "Changed");
        context.waitTicks(3);
        context.takeScreenshot("structures-changed");
        press(context, "Problems");
        press(context, "All");
        context.getInput().typeChars("hall 200");
        context.waitTicks(3);
        context.takeScreenshot("structures-search");
        clickRow(context, 1);
        expect("the structure that was clicked", new EnterStructure("camps/hall_200"), take(context));

        openStructures(context, send);
        press(context, "Publish 67");
        context.waitForScreen(ConfirmScreen.class);
        context.takeScreenshot("structures-sure");
        expect("what is published before anyone is sure", List.of(), List.copyOf(received));
        press(context, "Cancel");
        expect("the request for the states when the list is back", new FindStructures(), take(context));
        press(context, "Publish 67");
        press(context, "Publish");
        expect("what is published", new PublishStructures(), take(context));

        openStructures(context, send);
        press(context, "New plot");
        context.getInput().typeChars("War Drum");
        press(context, "Upgrades");
        context.waitTicks(3);
        context.takeScreenshot("new-plot");
        press(context, "Create");
        expect("the new plot", new CreatePlot("War Drum", "Upgrades"), take(context));

        openStructures(context, send);
        press(context, "Resize");
        context.waitTicks(3);
        final double[] row = context.computeOnClient(client -> {
            final double scale = client.getWindow().getGuiScale();
            final AbstractButton button = client.gui.screen().children().stream().filter(AbstractButton.class::isInstance)
                    .map(AbstractButton.class::cast).findFirst().orElseThrow();
            return new double[]{(button.getX() + 5) * scale, (button.getY() + 5) * scale};
        });
        context.getInput().setCursorPos(row[0], row[1]);
        context.waitTicks(5);
        context.takeScreenshot("resize");
        press(context, "-10");
        expect("the side that moves", new ResizePlot("camps/hall_1", ResizePlot.Side.NORTH, -10), take(context));
        send.accept(plots(context, 12, "changed"));
        context.waitTicks(5);
        context.takeScreenshot("resized");
        press(context, "Back");
    }

    private void openStructures(ClientGameTestContext context, Consumer<Object> send) {
        send.accept(new OpenScreen(OpenScreen.STRUCTURES));
        expect("the request for the states", new FindStructures(), take(context));
        context.waitTicks(3);
    }

    /** In rows of five in front of the player. Every third has a state. */
    private static Structures plots(ClientGameTestContext context, int size, String state) {
        final int[] at = context.computeOnClient(client -> new int[]{client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ()});
        return new Structures("Camp structures", List.of("Buildings", "Upgrades"), IntStream.range(0, 200).mapToObj(index -> {
            final int x = at[0] - 4 + index % 5 * 20;
            final int z = at[2] + 4 + index / 5 * 20;
            return new Structures.Structure("camps/hall_" + (index + 1), "Hall " + (index + 1), "Row " + (index / 5 + 1),
                    state == null ? null : index % 3 == 0 ? state : index % 7 == 0 ? "no-anchor" : index % 11 == 0 ? "later" : index == 1 ? "no-model" : "published",
                    index == 1 ? new MissingModel("lamp", MissingModel.NOT_IN_PACK) : null,
                    x, at[1], z, x + size - 1, at[1] + size - 1, z + size - 1);
        }).toList(), true);
    }

    private static void hoverRow(ClientGameTestContext context, int index) {
        final double[] at = context.computeOnClient(client -> {
            final IronList<?> rows = client.gui.screen().children().stream().filter(IronList.class::isInstance)
                    .map(widget -> (IronList<?>) widget).findAny().orElseThrow();
            final double scale = client.getWindow().getGuiScale();
            return new double[]{(rows.getX() + 60) * scale, (rows.getY() + index * IronList.ROW + 12) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
    }

    private static void clickRow(ClientGameTestContext context, int index) {
        context.runOnClient(client -> {
            final IronList<?> rows = client.gui.screen().children().stream().filter(IronList.class::isInstance)
                    .map(widget -> (IronList<?>) widget).findAny().orElseThrow();
            client.gui.screen().mouseClicked(new MouseButtonEvent(rows.getX() + 60, rows.getY() + index * IronList.ROW + 12,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
    }

    /** Off while something is missing. Another place is a click away. */
    private void publish(ClientGameTestContext context, Consumer<Object> send) {
        final PublishOptions.Datapoint arrival = new PublishOptions.Datapoint("ship_arrive", true);
        send.accept(new PublishOptions("New spawn", List.of(new PublishOptions.Place("broken", null, null)), List.of()));
        context.waitTicks(3);
        expect("a screen for broken options", null, context.computeOnClient(client -> client.gui.screen()));

        send.accept(new PublishOptions("New spawn", List.of(
                new PublishOptions.Place("Spawn", "Old spawn", List.of(arrival, new PublishOptions.Datapoint("ship_berth", false))),
                new PublishOptions.Place("Camp", "New spawn", List.of(arrival))), List.of()));
        context.waitTicks(5);
        context.takeScreenshot("publish");
        press(context, "Publish");
        context.waitForScreen(ConfirmScreen.class);
        expect("what is published before anyone is sure", List.of(), List.copyOf(received));
        press(context, "Cancel");
        press(context, "Publish");
        press(context, "Publish");
        expect("the build and where it is live", new PublishBuild("New spawn", "Camp"), take(context));

        send.accept(new PublishOptions("New spawn", List.of(
                new PublishOptions.Place("Spawn", "Old spawn", List.of(arrival, new PublishOptions.Datapoint("ship_berth", false)))), List.of()));
        context.waitTicks(5);
        press(context, "Change");
        context.waitTicks(3);
        context.takeScreenshot("publish-places");
        context.runOnClient(client -> {
            final IronList<?> rows = client.gui.screen().children().stream().filter(IronList.class::isInstance)
                    .map(widget -> (IronList<?>) widget).findAny().orElseThrow();
            // Below the row for no place
            client.gui.screen().mouseClicked(new MouseButtonEvent(rows.getX() + 60, rows.getY() + IronList.ROW + 12,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
        context.waitTicks(3);
        context.takeScreenshot("publish-missing");
        press(context, "Publish");
        context.waitTicks(3);
        expect("a publish without what the place needs", List.of(), List.copyOf(received));
        press(context, "Back");

        send.accept(new PublishOptions("New spawn", List.of(new PublishOptions.Place("Camp", "Old camp", List.of(arrival))), List.of()));
        context.waitTicks(5);
        press(context, "Change");
        context.waitTicks(3);
        clickRow(context, 1);
        context.waitTicks(3);
        press(context, "Publish");
        context.waitTicks(3);
        context.takeScreenshot("publish-sure");
        context.runOnClient(client -> client.gui.setScreen(null));

        send.accept(new PublishOptions("New spawn", List.of(new PublishOptions.Place("Camp", "New spawn", List.of(arrival))),
                List.of(new MissingModel("lamp", MissingModel.NOT_IN_PACK), new MissingModel("old_sign", MissingModel.UNPUBLISHED))));
        context.waitTicks(5);
        context.takeScreenshot("publish-models");
        press(context, "Publish");
        context.waitTicks(3);
        expect("a publish with a model nobody would see", List.of(), List.copyOf(received));
        press(context, "Back");
    }

    /** The button works in an uploaded world only. */
    private void editHere(ClientGameTestContext context, Consumer<Object> send) {
        send.accept(new Buttons(List.of(new Buttons.Button(Press.EDIT_HERE, "minecraft:brush", "Edit here"))));
        send.accept(new OpenScreen(OpenScreen.NEW_BUILD));
        context.waitTicks(5);
        expect("a screen to edit a world that is no upload", null, context.computeOnClient(client -> client.gui.screen()));
        context.runOnClient(client -> client.gui.setScreen(new PauseScreen(true)));
        hover(context, 0);
        context.takeScreenshot("edit-here-off");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        expect("a press on a button that is off", List.of(), List.copyOf(received));
        context.runOnClient(client -> client.gui.setScreen(null));

        send.accept(new Visit("w", "spawn_final"));
        context.waitTicks(5);
        context.takeScreenshot("visit");
        context.runOnClient(client -> client.gui.setScreen(new PauseScreen(true)));
        hover(context, 0);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        expect("the press", new Press(Press.EDIT_HERE), take(context));
        send.accept(new OpenScreen(OpenScreen.NEW_BUILD));
        context.waitTicks(5);
        context.takeScreenshot("edit-here");
        press(context, "Create");
        expect("the build of an upload", new CreateBuild("spawn_final", "w"), take(context));
        send.accept(new Visit(null, null));
    }

    /** The end of a row deletes, once the player is sure. */
    private void delete(ClientGameTestContext context, Consumer<Object> send) {
        send.accept(new OpenScreen(OpenScreen.UPLOADS));
        take(context);
        send.accept(new Uploads(List.of(new Uploads.Upload("a", "tower", Uploads.Upload.SCHEMATIC, 1)), true));
        context.waitTicks(5);
        for (String answer : List.of("Cancel", "Delete")) {
            context.runOnClient(client -> {
                final IronList<?> rows = client.gui.screen().children().stream().filter(IronList.class::isInstance)
                        .map(widget -> (IronList<?>) widget).findAny().orElseThrow();
                // Below the folder that failed
                client.gui.screen().mouseClicked(new MouseButtonEvent(rows.getRowLeft() + rows.getRowWidth() - 10,
                        rows.getY() + IronList.ROW + 12, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
            });
            context.waitTicks(3);
            context.takeScreenshot("uploads-delete");
            expect("what a click on delete does", List.of(), List.copyOf(received));
            press(context, answer);
            expect("the request for the uploads", new FindUploads(), take(context));
        }
        expect("the upload to delete", new DeleteUpload("a"), take(context));
        press(context, "Back");
    }

    /** A folder travels as a zip, and one without a world stays here. */
    private void uploadWorld(ClientGameTestContext context, Consumer<Object> send) {
        final List<Path> folders;
        try {
            final Path world = Files.createTempDirectory("spawn_final");
            Files.write(world.resolve("level.dat"), new byte[1]);
            Files.write(Files.createDirectory(world.resolve("region")).resolve("r.0.0.mca"), new byte[2]);
            Files.write(Files.createDirectory(world.resolve("playerdata")).resolve("someone.dat"), new byte[3]);
            folders = List.of(world, Files.createTempDirectory("holiday"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        send.accept(new OpenScreen(OpenScreen.UPLOADS));
        take(context);
        send.accept(new Uploads(List.of(), true));
        context.runOnClient(client -> client.gui.screen().onFilesDrop(folders));

        final StartUpload offer = (StartUpload) take(context);
        expect("the name of the zip", folders.getFirst().getFileName() + ".zip", offer.getName());
        send.accept(new UploadStatus(offer.getId(), UploadStatus.SENDING, 0, null));
        final List<String> packed = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(((UploadPart) take(context)).getBytes()))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                packed.add(entry.getName());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        expect("what is packed", List.of("level.dat", "region/r.0.0.mca"), packed);
        send.accept(new UploadStatus(offer.getId(), UploadStatus.DONE, offer.getSize(), null));
        take(context);
        context.waitTicks(10);
        context.takeScreenshot("uploads-no-world");
        expect("what is sent of a folder without a world", List.of(), List.copyOf(received));
        press(context, "Back");
    }

    private static void press(ClientGameTestContext context, String label) {
        context.runOnClient(client -> {
            final AbstractButton button = client.gui.screen().children().stream()
                    .filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                    .filter(widget -> widget.getMessage().getString().equals(label))
                    .findAny().orElseThrow();
            client.gui.screen().mouseClicked(new MouseButtonEvent(button.getX() + 5, button.getY() + 5,
                    new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
    }

    private static BuildPage page(String search, int offset, int total) {
        return new BuildPage(search, offset, total, 5, total, "build-7", IntStream.range(offset, Math.min(offset + 50, total))
                .mapToObj(index -> new BuildPage.Build("build-" + index, index % 7 == 0 ? List.of("Mira", "Tovan") : index == 2 ? List.of("WWWWWWWWWWWWWWWW", "Ada") : List.of(), index < 5, index == 1, index % 4 == 0 ? 5 : 0))
                .toList());
    }

    private static BuildGrid grid(Minecraft client) {
        return client.gui.screen().children().stream().filter(BuildGrid.class::isInstance).map(BuildGrid.class::cast)
                .findAny().orElseThrow();
    }

    private Object take(ClientGameTestContext context) {
        return take(context, received);
    }

    private static Object take(ClientGameTestContext context, BlockingQueue<Object> received) {
        context.waitFor(client -> !received.isEmpty());
        return received.remove();
    }

    /** The labels of the mod's buttons in a fresh escape menu. */
    static List<String> labels(ClientGameTestContext context) {
        return context.computeOnClient(client -> {
            final Screen menu = new PauseScreen(true);
            client.gui.setScreen(menu);
            final List<String> labels = Screens.getWidgets(menu).stream().filter(IconButton.class::isInstance)
                    .map(button -> button.getMessage().getString()).toList();
            client.gui.setScreen(null);
            return labels;
        });
    }

    /** Five buttons under those of the game, also in the smallest window it scales for. */
    private static void seeMenu(ClientGameTestContext context) {
        seeMenuAt(context, 1920, 1080);
        seeMenuAt(context, 640, 480);
        context.getInput().resizeWindow(1920, 1080);
        context.waitTicks(3);
    }

    private static void seeMenuAt(ClientGameTestContext context, int width, int height) {
        context.getInput().resizeWindow(width, height);
        context.waitTicks(3);
        context.runOnClient(client -> {
            client.gui.setScreen(new PauseScreen(true));
            final Screen menu = client.gui.screen();
            final List<IconButton> ours = Screens.getWidgets(menu).stream().filter(IconButton.class::isInstance).map(IconButton.class::cast).toList();
            final int above = Screens.getWidgets(menu).stream().filter(widget -> !(widget instanceof IconButton)).mapToInt(AbstractWidget::getBottom).max().orElseThrow();
            if (ours.isEmpty() || ours.stream().anyMatch(button -> button.getY() < above || button.getBottom() > menu.height)) {
                throw new AssertionError("The buttons aren't between %d and %d".formatted(above, menu.height));
            }
        });
        context.takeScreenshot("escape-menu-" + height);
        context.runOnClient(client -> client.gui.setScreen(null));
    }

    static void hover(ClientGameTestContext context, int index) {
        final double[] position = context.computeOnClient(client -> {
            final IconButton button = Screens.getWidgets(client.gui.screen()).stream()
                    .filter(IconButton.class::isInstance).map(IconButton.class::cast).toList().get(index);
            final double scale = client.getWindow().getGuiScale();
            return new double[]{(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + button.getHeight() / 2.0) * scale};
        });
        context.getInput().setCursorPos(position[0], position[1]);
        context.waitTicks(3);
    }

    static void expect(String what, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("Expected %s to be %s but got %s".formatted(what, expected, actual));
        }
    }
}
