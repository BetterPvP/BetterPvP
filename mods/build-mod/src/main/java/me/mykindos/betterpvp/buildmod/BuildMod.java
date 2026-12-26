package me.mykindos.betterpvp.buildmod;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.mykindos.betterpvp.buildmod.protocol.BuildPage;
import me.mykindos.betterpvp.buildmod.protocol.BuildPicture;
import me.mykindos.betterpvp.buildmod.protocol.Buttons;
import me.mykindos.betterpvp.buildmod.protocol.Choices;
import me.mykindos.betterpvp.buildmod.protocol.DatapointAnswer;
import me.mykindos.betterpvp.buildmod.protocol.DatapointChanged;
import me.mykindos.betterpvp.buildmod.protocol.DatapointRemoved;
import me.mykindos.betterpvp.buildmod.protocol.DatapointTypeList;
import me.mykindos.betterpvp.buildmod.protocol.Datapoints;
import me.mykindos.betterpvp.buildmod.protocol.Effects;
import me.mykindos.betterpvp.buildmod.protocol.Hello;
import me.mykindos.betterpvp.buildmod.protocol.ModelAnimations;
import me.mykindos.betterpvp.buildmod.protocol.ModelMotion;
import me.mykindos.betterpvp.buildmod.protocol.Noclip;
import me.mykindos.betterpvp.buildmod.protocol.OpenScreen;
import me.mykindos.betterpvp.buildmod.protocol.Press;
import me.mykindos.betterpvp.buildmod.protocol.PublishOptions;
import me.mykindos.betterpvp.buildmod.protocol.StructureBlocks;
import me.mykindos.betterpvp.buildmod.protocol.Structures;
import me.mykindos.betterpvp.buildmod.protocol.UploadStatus;
import me.mykindos.betterpvp.buildmod.protocol.Uploads;
import me.mykindos.betterpvp.buildmod.protocol.Visit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

/** Says hello to every server and shows the buttons that one of ours answers with. */
public final class BuildMod implements ClientModInitializer {

    private static final int GAP = 4;
    /** Of the game's own buttons in the escape menu. */
    private static final int MENU_WIDTH = 204;
    private static final int HALF_WIDTH = 98;
    private static final int MOST_BUTTONS = 8;
    private static final int NOTICE_HEIGHT = 46;

    private final Outbox outbox = new Outbox();
    private final PlotView plots = new PlotView();
    private final DatapointView datapoints = new DatapointView();
    private final DatapointTools tools = new DatapointTools(datapoints);
    private final BuildCamera camera = new BuildCamera();
    private final BuildAlbum album = new BuildAlbum();
    ModUpdates updates;
    private List<Buttons.Button> buttons = List.of();
    /** The uploaded world the player looks around in. */
    private @Nullable Visit visiting;

    @Override
    public void onInitializeClient() {
        updates = ModUpdates.create();
        PayloadTypeRegistry.serverboundPlay().register(BuildPayload.TYPE, BuildPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BuildPayload.TYPE, BuildPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UploadPayload.TYPE, UploadPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(BuildPayload.TYPE, (payload, context) ->
                payload.read().ifPresent(this::receive));
        // Moving between servers behind a proxy joins again without a disconnect
        ClientPlayConnectionEvents.JOIN.register((connection, sender, client) -> {
            leave();
            ClientPlayNetworking.send(BuildPayload.of(new Hello(Hello.PROTOCOL)));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> client.execute(this::leave));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null) {
                outbox.tick();
                plots.tick(client);
                NoclipMode.tick(client);
                tools.tick(client);
                datapoints.tick(client);
                camera.tick(client);
            }
        });
        tools.register();
        PictureInPictureRendererRegistry.register(context -> new FigureRenderer());
        LevelRenderEvents.COLLECT_SUBMITS.register(datapoints::drawInWorld);
        LevelRenderEvents.COLLECT_SUBMITS.register(plots::drawNames);
        LevelRenderEvents.END_MAIN.register(context -> camera.shoot(Minecraft.getInstance()));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("betterpvp-build", "visit"), (graphics, delta) -> {
            if (visiting != null) {
                extractVisit(graphics, visiting.getName());
            }
            extractNotice(graphics, visiting == null ? 2 : 40);
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // Datapoints are only sent in a build
            if ((screen instanceof PauseScreen || screen instanceof ChatScreen) && client.level != null && datapoints.isIn(client.level)) {
                camera.aim();
            }
            if (screen instanceof PauseScreen menu && menu.showsPauseMenu()) {
                addButtons(screen);
                // The menu blurs the one behind it
                ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, delta) -> {
                    // In a small window the buttons need that room
                    if (Screens.getWidgets(shown).stream().allMatch(widget -> widget.getY() > 2 + NOTICE_HEIGHT)) {
                        extractNotice(graphics, 2);
                    }
                });
            }
        });
    }

    private void leave() {
        updates.leave();
        forget();
    }

    /** What a server sent. */
    private void forget() {
        buttons = List.of();
        visiting = null;
        plots.clear();
        datapoints.clear();
        tools.clear();
        camera.cancel();
        album.clear();
        NoclipMode.set(false);
        outbox.clear();
    }

    private void receive(Object message) {
        final Minecraft client = Minecraft.getInstance();
        if (message instanceof Buttons shown && shown.getButtons() != null) {
            updates.greet(shown);
            if (updates.isOff()) {
                forget();
            }
            buttons = shown.getButtons().stream().filter(BuildMod::isUsable).limit(MOST_BUTTONS).toList();
        } else if (updates.isOff()) {
            return;
        } else if (message instanceof OpenScreen open && OpenScreen.BUILDS.equals(open.getScreen())) {
            client.gui.setScreen(BuildsScreen.toEnter(album));
        } else if (message instanceof OpenScreen open && OpenScreen.NEW_BUILD.equals(open.getScreen()) && visiting != null) {
            client.gui.setScreen(new NewBuildScreen(album, null, visiting.getId(), visiting.getId(), visiting.getName()));
        } else if (message instanceof BuildPage page && client.gui.screen() instanceof BuildsScreen builds) {
            builds.show(page);
        } else if (message instanceof BuildPicture picture) {
            album.show(picture);
        } else if (message instanceof OpenScreen open && OpenScreen.UPLOADS.equals(open.getScreen())) {
            client.gui.setScreen(new UploadsScreen(outbox));
        } else if (message instanceof PublishOptions options && PublishScreen.isUsable(options)) {
            client.gui.setScreen(new PublishScreen(options));
        } else if (message instanceof Uploads uploads && client.gui.screen() instanceof UploadsScreen screen) {
            screen.show(uploads);
        } else if (message instanceof Structures structures && PlotView.isUsable(structures)) {
            plots.show(client, structures);
            if (client.gui.screen() instanceof StructuresScreen screen) {
                screen.show();
            } else if (client.gui.screen() instanceof ResizeScreen screen) {
                screen.show();
            }
        } else if (message instanceof OpenScreen open && OpenScreen.STRUCTURES.equals(open.getScreen()) && plots.isIn(client)) {
            client.gui.setScreen(new StructuresScreen(plots));
        } else if (message instanceof DatapointTypeList list) {
            datapoints.setTypes(list.getTypes());
        } else if (message instanceof Datapoints sent) {
            datapoints.show(client, sent);
        } else if (message instanceof DatapointChanged changed) {
            datapoints.put(changed.getDatapoint());
        } else if (message instanceof DatapointAnswer answer) {
            tools.answer(answer);
        } else if (message instanceof Noclip noclip) {
            NoclipMode.set(noclip.isOn());
        } else if (message instanceof Choices choices) {
            tools.show(choices);
        } else if (message instanceof ModelAnimations animations) {
            tools.show(animations);
        } else if (message instanceof ModelMotion motion) {
            tools.getMotions().show(motion);
        } else if (message instanceof Effects effects) {
            tools.show(effects);
        } else if (message instanceof StructureBlocks blocks) {
            datapoints.show(blocks);
        } else if (message instanceof DatapointRemoved removed) {
            datapoints.remove(removed.getId());
        } else if (message instanceof Visit visit) {
            visiting = visit.getId() == null || visit.getName() == null ? null : visit;
        } else if (message instanceof UploadStatus status) {
            final boolean arrived = outbox.show(status);
            if (client.gui.screen() instanceof UploadsScreen screen && arrived) {
                screen.refresh();
                screen.find();
            }
        }
    }

    /** The warning that the mod is old, twice as large as other text where that fits. */
    private void extractNotice(GuiGraphicsExtractor graphics, int top) {
        updates.notice().ifPresent(notice -> {
            final Font font = Minecraft.getInstance().font;
            final int middle = graphics.guiWidth() / 2;
            final int scale = 2 * (font.width(notice.getTitle()) + PanelScreen.PADDING) > graphics.guiWidth() ? 1 : 2;
            final int width = Math.max(scale * font.width(notice.getTitle()), font.width(notice.getWhy())) + 2 * PanelScreen.PADDING;
            PanelScreen.frame(graphics, middle - width / 2, top, width, NOTICE_HEIGHT);
            graphics.pose().pushMatrix();
            graphics.pose().translate(middle, top + 10);
            graphics.pose().scale(scale);
            graphics.centeredText(font, notice.getTitle(), 0, 0, notice.getColor());
            graphics.pose().popMatrix();
            graphics.centeredText(font, notice.getWhy(), middle, top + 30, PanelScreen.CREAM);
        });
    }

    private static void extractVisit(GuiGraphicsExtractor graphics, String name) {
        final Font font = Minecraft.getInstance().font;
        final Component title = Component.translatable("betterpvp-build.visit", name);
        final Component kind = Component.translatable("betterpvp-build.visit.kind");
        final int width = Math.max(font.width(title), font.width(kind)) + 2 * PanelScreen.PADDING;
        final int middle = graphics.guiWidth() / 2;
        PanelScreen.frame(graphics, middle - width / 2, 2, width, 34);
        graphics.centeredText(font, title, middle, 10, PanelScreen.CREAM);
        graphics.centeredText(font, kind, middle, 21, PanelScreen.GRAY);
    }

    /** Any server can send buttons, and a broken one would crash the game each time the menu opens. */
    private static boolean isUsable(Buttons.Button button) {
        return button != null && button.getAction() != null && button.getLabel() != null
                && button.getIcon() != null && Identifier.tryParse(button.getIcon()) != null
                && (button.getLink() == null || link(button).isPresent());
    }

    /** Only web addresses. */
    private static Optional<URI> link(Buttons.Button button) {
        try {
            return Optional.of(Util.parseAndValidateUntrustedUri(button.getLink()));
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }

    private void addButtons(Screen screen) {
        final List<IconButton> added = new ArrayList<>();
        // A server only sends one that is too old a link, which is for when it can't update by itself
        if (!updates.isOff() || updates.isStuck()) {
            for (Buttons.Button button : buttons) {
                final IconButton shown = new IconButton(button.getIcon(), Component.literal(button.getLabel()), () -> press(screen, button));
                // A build can be changed already
                shown.active = visiting != null || !Press.EDIT_HERE.equals(button.getAction());
                added.add(shown);
            }
        }
        final List<IconButton> updating = new ArrayList<>();
        if (updates.isSupported() && !buttons.isEmpty()) {
            final IconButton update = new IconButton("minecraft:hopper", Component.translatable("betterpvp-build.update.now"), () -> {
                updates.update();
                screen.onClose();
            });
            update.active = updates.canUpdate();
            updating.add(update);
            final IconButton auto = new IconButton("minecraft:clock", Component.translatable(updates.isAuto() ? "betterpvp-build.update.auto-on" : "betterpvp-build.update.auto-off"), () -> {
                updates.switchAuto();
                Minecraft.getInstance().gui.setScreen(new PauseScreen(true));
            });
            auto.setTooltip(Tooltip.create(Component.translatable("betterpvp-build.update.auto")));
            updating.add(auto);
        }
        final List<AbstractWidget> widgets = Screens.getWidgets(screen);
        final int left = (screen.width - MENU_WIDTH) / 2;
        // Other mods can have theirs beside it
        final List<AbstractWidget> menu = widgets.stream().filter(widget -> widget.getX() >= left && widget.getRight() <= left + MENU_WIDTH).toList();
        final int top = menu.stream().mapToInt(AbstractWidget::getY).min().orElse(0);
        final int bottom = menu.stream().mapToInt(AbstractWidget::getBottom).max().orElse(0);
        final int rows = (added.size() + 1) / 2 + updating.size() / 2;
        // In a small window the menu moves up, as far as there is room
        final int over = Math.clamp(bottom + rows * (GAP + IconButton.HEIGHT) + GAP - screen.height, 0, Math.max(0, top - GAP));
        menu.forEach(widget -> widget.setY(widget.getY() - over));
        int y = bottom - over + GAP;
        for (List<IconButton> group : List.of(added, updating)) {
            for (int index = 0; index < group.size(); index++) {
                // The last one takes the whole row when it's alone there
                final boolean whole = index % 2 == 0 && index == group.size() - 1;
                group.get(index).setRectangle(whole ? MENU_WIDTH : HALF_WIDTH, IconButton.HEIGHT, left + index % 2 * (MENU_WIDTH - HALF_WIDTH), y + index / 2 * (GAP + IconButton.HEIGHT));
            }
            widgets.addAll(group);
            y += (group.size() + 1) / 2 * (GAP + IconButton.HEIGHT);
        }
    }

    /** Back to the game, where the server's answer shows. The game shows a link before it opens it, with a warning. */
    private static void press(Screen screen, Buttons.Button button) {
        if (button.getLink() != null) {
            ConfirmLinkScreen.confirmLinkNow(screen, link(button).orElseThrow(), false);
            return;
        }
        screen.onClose();
        ClientPlayNetworking.send(BuildPayload.of(new Press(button.getAction())));
    }
}
